package dev.thor.rombutler.data.archive

import dev.thor.rombutler.R
import dev.thor.rombutler.data.files.ArchiveTrash
import dev.thor.rombutler.di.IoDispatcher
import dev.thor.rombutler.domain.model.ArchiveType
import dev.thor.rombutler.domain.repository.RomExtractor
import dev.thor.rombutler.domain.text.UserFacingException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.Properties
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [RomExtractor] built on the [ArchiveEntrySource] implementations plus
 * plain-file moves for loose ROMs.
 *
 * Every group is written as a small transaction: new data first lands in
 * hidden partial files, occupied targets are backed up, and only verified
 * files replace the originals. Failures restore both sources and targets.
 *
 * Cancelling the caller stops a group at the next written block and rolls it
 * back. The work itself runs [NonCancellable], so a group that did get
 * committed is reported as such even after a late cancel. This needs a caller
 * on the same dispatcher (as [dev.thor.rombutler.extraction.ExtractionManager]
 * is): switching back to another one would drop the result.
 */
@Singleton
class ArchiveRomExtractor @Inject constructor(
    private val sourceFactory: ArchiveEntrySourceFactory,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : RomExtractor {

    /**
     * Folders already checked for leftovers of a killed process. The check
     * lists the whole folder, which is slow for thousands of ROMs, and nothing
     * new can turn up during a run: failed groups clean up after themselves.
     */
    private val recoveredDirs = ConcurrentHashMap.newKeySet<String>()

    override fun startRun() = recoveredDirs.clear()

    override suspend fun extractGroup(
        archivePath: String,
        archiveType: ArchiveType,
        entryPaths: List<String>,
        targetDir: String,
        replaceExisting: Boolean,
        expectedBytes: Long,
        onBytesWritten: (Long) -> Unit,
    ): Result<List<String>> {
        val onBytes = cancellable(onBytesWritten)
        return withContext(ioDispatcher + NonCancellable) {
            runCatching {
                val archiveFile = File(archivePath)
                if (!archiveFile.isFile) {
                    throw UserFacingException(R.string.error_source_archive_missing, archivePath)
                }
                val dir = prepareTargetDir(targetDir, expectedBytes)

                // Flatten archive subfolders: the ROM lands directly in the target.
                val targets = entryPaths.associateWith { entryPath ->
                    File(dir, entryPath.replace('\\', '/').substringAfterLast('/'))
                }
                validateTargets(targets.values, replaceExisting)
                val transactions = linkedMapOf<File, StagedTarget>()

                try {
                    targets.values.forEach { target ->
                        transactions[target] = createStagedTarget(
                            dir = dir,
                            target = target,
                            kind = TransactionKind.EXTRACT,
                        )
                    }
                    sourceFactory.forType(archiveType).extractEntries(
                        archiveFile,
                        targets.mapValues { (_, target) -> transactions.getValue(target).staged },
                        onBytes,
                    )
                    commitStaged(transactions.values, replaceExisting)
                    finishCommit(transactions.values)
                } catch (e: Throwable) {
                    rollbackCommit(transactions.values)
                    transactions.values.forEach { it.staged.delete() }
                    cleanupJournals(transactions.values)
                    throw e.toUserFacingExtractionError()
                }
                targets.values.map { it.absolutePath }
            }
        }
    }

    override suspend fun moveFiles(
        sourcePaths: List<String>,
        targetDir: String,
        replaceExisting: Boolean,
        onBytesWritten: (Long) -> Unit,
    ): Result<List<String>> {
        val onBytes = cancellable(onBytesWritten)
        return withContext(ioDispatcher + NonCancellable) {
            runCatching {
                val sources = sourcePaths.map { path ->
                    File(path).also {
                        if (!it.isFile) throw UserFacingException(R.string.error_source_file_missing, path)
                    }
                }
                val dir = prepareTargetDir(targetDir, expectedBytes = sources.sumOf { it.length() })
                val targets = sources.associateWith { File(dir, it.name) }
                validateTargets(targets.values, replaceExisting)

                val prepared = mutableListOf<PreparedMove>()
                try {
                    for ((source, target) in targets) {
                        val item = PreparedMove(
                            source = source,
                            transaction = createStagedTarget(
                                dir = dir,
                                target = target,
                                kind = TransactionKind.MOVE,
                                source = source,
                            ),
                        )
                        prepared += item
                        if (source.renameTo(item.transaction.staged)) {
                            item.sourceMovedToStage = true
                            // Same-volume rename is instant; report the full size at once.
                            onBytes(item.transaction.staged.length())
                        } else {
                            copyVerified(source, item.transaction.staged, onBytes)
                        }
                    }

                    commitStaged(prepared.map { it.transaction }, replaceExisting)

                    // Cross-volume copies keep their source until every target is
                    // committed. The group can therefore still be fully restored.
                    for (item in prepared.filterNot { it.sourceMovedToStage }) {
                        if (!item.source.delete()) {
                            throw UserFacingException(R.string.error_source_not_deleted, item.source.absolutePath)
                        }
                    }

                    finishCommit(prepared.map { it.transaction })
                } catch (e: Throwable) {
                    rollbackCommit(prepared.map { it.transaction })
                    restoreMoveSources(prepared)
                    cleanupJournals(prepared.map { it.transaction })
                    throw e
                }
                targets.values.map { it.absolutePath }
            }
        }
    }

    /** Progress callback that also aborts the work once the caller is cancelled. */
    private suspend fun cancellable(onBytesWritten: (Long) -> Unit): (Long) -> Unit {
        val caller = currentCoroutineContext()
        return { delta ->
            caller.ensureActive()
            onBytesWritten(delta)
        }
    }

    override suspend fun deleteArchive(archivePath: String): Boolean =
        withContext(ioDispatcher) {
            File(archivePath).delete()
        }

    override suspend fun moveToTrash(archivePath: String): Boolean =
        withContext(ioDispatcher) {
            ArchiveTrash.put(File(archivePath))
        }

    /** Creates the target dir and verifies free space when [expectedBytes] > 0. */
    private fun prepareTargetDir(targetDir: String, expectedBytes: Long): File {
        val dir = File(targetDir)
        if (!dir.isDirectory && !dir.mkdirs()) {
            throw UserFacingException(R.string.error_folder_not_created, targetDir)
        }
        if (recoveredDirs.add(dir.absolutePath)) recoverInterruptedTransactions(dir)
        if (expectedBytes > 0) {
            val usable = dir.usableSpace
            if (usable in 1 until expectedBytes + SPACE_MARGIN_BYTES) {
                throw UserFacingException(
                    R.string.error_storage_full,
                    expectedBytes / MB,
                    usable / MB,
                )
            }
        }
        return dir
    }

    /** Validates collisions without modifying any existing target. */
    private fun validateTargets(targets: Collection<File>, replaceExisting: Boolean) {
        val duplicateNames = targets.groupBy { it.name.lowercase() }.filterValues { it.size > 1 }
        if (duplicateNames.isNotEmpty()) {
            throw UserFacingException(
                R.string.error_duplicate_entries,
                duplicateNames.keys.first(),
            )
        }
        for (target in targets) {
            if (target.exists() && !replaceExisting) {
                throw UserFacingException(R.string.error_target_exists, target.absolutePath)
            }
        }
    }

    /**
     * Backs up occupied targets and promotes staged files. Backups remain
     * until [finishCommit] so callers can still roll back later steps.
     */
    private fun commitStaged(items: Collection<StagedTarget>, replaceExisting: Boolean) {
        for (item in items) {
            if (!item.target.exists()) continue
            if (!replaceExisting) {
                throw UserFacingException(R.string.error_target_exists, item.target.absolutePath)
            }
            val backup = backupFileFor(item.target)
            if (!item.target.renameTo(backup)) {
                throw UserFacingException(
                    R.string.error_target_not_backed_up,
                    item.target.absolutePath,
                )
            }
            item.backup = backup
        }

        for (item in items) {
            if (!item.staged.renameTo(item.target)) {
                throw UserFacingException(
                    R.string.error_target_not_written,
                    item.target.absolutePath,
                )
            }
            item.committed = true
        }
    }

    /** Finalizes a successful transaction by discarding the old targets. */
    private fun finishCommit(items: Collection<StagedTarget>) {
        items.forEach { item ->
            item.backup?.delete()
            item.backup = null
            item.journal.delete()
        }
    }

    /** Restores newly committed files to staging and puts old targets back. */
    private fun rollbackCommit(items: Collection<StagedTarget>) {
        for (item in items.toList().asReversed()) {
            if (item.committed && item.target.exists()) {
                if (!item.target.renameTo(item.staged)) {
                    runCatching {
                        copyVerified(item.target, item.staged) {}
                        item.target.delete()
                    }
                }
                item.committed = false
            }
        }
        for (item in items.toList().asReversed()) {
            val backup = item.backup ?: continue
            if (backup.exists()) {
                if (item.target.exists()) item.target.delete()
                backup.renameTo(item.target)
            }
            item.backup = null
        }
    }

    /** Restores loose sources that were renamed or copied into staging. */
    private fun restoreMoveSources(items: Collection<PreparedMove>) {
        for (item in items.toList().asReversed()) {
            val staged = item.transaction.staged
            if (!staged.exists()) continue
            if (item.source.exists()) {
                staged.delete()
            } else if (!staged.renameTo(item.source)) {
                runCatching {
                    item.source.parentFile?.mkdirs()
                    copyVerified(staged, item.source) {}
                    staged.delete()
                }
            }
        }
    }

    /**
     * Persists recovery metadata before a staged file can contain data.
     * A hard process kill can therefore distinguish disposable extraction
     * bytes from a moved source file that must be restored.
     */
    private fun createStagedTarget(
        dir: File,
        target: File,
        kind: TransactionKind,
        source: File? = null,
    ): StagedTarget {
        val id = UUID.randomUUID().toString()
        val staged = File(dir, ".thor-$id.partial")
        val journal = File(dir, ".thor-$id$TRANSACTION_SUFFIX")
        val journalTemp = File(dir, ".thor-$id$TRANSACTION_TEMP_SUFFIX")
        val properties = Properties().apply {
            setProperty(JOURNAL_KIND, kind.id)
            setProperty(JOURNAL_STAGED_NAME, staged.name)
            setProperty(JOURNAL_TARGET_PATH, target.absolutePath)
            source?.let { setProperty(JOURNAL_SOURCE_PATH, it.absolutePath) }
        }

        try {
            FileOutputStream(journalTemp).use { output ->
                properties.store(output, null)
                output.fd.sync()
            }
            if (!journalTemp.renameTo(journal)) {
                throw UserFacingException(R.string.error_target_not_written, target.absolutePath)
            }
        } catch (error: Throwable) {
            journalTemp.delete()
            journal.delete()
            throw error
        }
        return StagedTarget(target = target, staged = staged, journal = journal)
    }

    private fun backupFileFor(target: File): File =
        File(target.parentFile, ".${target.name}$BACKUP_SUFFIX")

    /**
     * Repairs the tiny commit window after an OS process kill. A missing
     * target means its backup must be restored; an existing target means the
     * new file was already committed and the stale backup can be discarded.
     */
    private fun recoverInterruptedTransactions(dir: File) {
        dir.listFiles().orEmpty()
            .filter { it.isFile && it.name.startsWith(".thor-") && it.name.endsWith(TRANSACTION_SUFFIX) }
            .forEach { recoverTransaction(it, dir) }

        dir.listFiles().orEmpty()
            .filter { it.isFile && it.name.startsWith('.') && it.name.endsWith(BACKUP_SUFFIX) }
            .forEach { backup ->
                val targetName = backup.name.removePrefix(".").removeSuffix(BACKUP_SUFFIX)
                val target = File(dir, targetName)
                if (target.exists()) {
                    backup.delete()
                } else {
                    backup.renameTo(target)
                }
            }
        val cutoff = System.currentTimeMillis() - PARTIAL_RETENTION_MILLIS
        dir.listFiles().orEmpty()
            .filter {
                it.isFile &&
                    it.name.startsWith(".thor-") &&
                    (it.name.endsWith(".partial") || it.name.endsWith(TRANSACTION_TEMP_SUFFIX)) &&
                    it.lastModified() < cutoff
            }
            .forEach { it.delete() }
    }

    /** Recovers one journal left by a process kill; malformed journals stay untouched. */
    private fun recoverTransaction(journal: File, dir: File) {
        runCatching {
            val properties = Properties().apply {
                journal.inputStream().use(::load)
            }
            val stagedName = properties.getProperty(JOURNAL_STAGED_NAME)
                ?.takeIf { '/' !in it && '\\' !in it }
                ?: throw IOException("Invalid staged name")
            val staged = File(dir, stagedName)
            val target = File(
                properties.getProperty(JOURNAL_TARGET_PATH)
                    ?: throw IOException("Journal has no target"),
            )
            if (target.parentFile?.canonicalFile != dir.canonicalFile) {
                throw IOException("Target is outside of the journal folder")
            }

            when (properties.getProperty(JOURNAL_KIND)) {
                TransactionKind.EXTRACT.id -> deleteRecoveredFile(staged)
                TransactionKind.MOVE.id -> recoverInterruptedMove(
                    staged = staged,
                    target = target,
                    sourcePath = properties.getProperty(JOURNAL_SOURCE_PATH),
                )
                else -> throw IOException("Unknown journal kind")
            }
            journal.delete()
        }
    }

    /** Restores a staged source, or drops a partial copy when the source still exists. */
    private fun recoverInterruptedMove(staged: File, target: File, sourcePath: String?) {
        if (!staged.isFile) return
        val source = sourcePath?.let(::File)
            ?: throw IOException("Journal has no source")
        when {
            target.isFile || source.isFile -> deleteRecoveredFile(staged)
            else -> {
                source.parentFile?.let { parent ->
                    if (!parent.isDirectory && !parent.mkdirs()) {
                        throw IOException("Source folder could not be restored")
                    }
                }
                if (!staged.renameTo(source)) {
                    copyVerified(staged, source) {}
                    if (!staged.delete()) {
                        throw IOException("Staged source could not be removed")
                    }
                }
            }
        }
    }

    private fun deleteRecoveredFile(file: File) {
        if (file.exists() && !file.delete()) {
            throw IOException("Staged file could not be removed: ${file.absolutePath}")
        }
    }

    private fun cleanupJournals(items: Collection<StagedTarget>) {
        items.forEach { it.journal.delete() }
    }

    private fun copyVerified(source: File, target: File, onBytes: (Long) -> Unit) {
        try {
            source.inputStream().use { input ->
                ProgressOutputStream(target.outputStream(), onBytes).use { output ->
                    input.copyTo(output, bufferSize = 1024 * 1024)
                }
            }
            if (target.length() != source.length()) {
                throw UserFacingException(R.string.error_copy_incomplete)
            }
        } catch (e: Exception) {
            target.delete()
            throw e
        }
    }

    private fun Throwable.toUserFacingExtractionError(): Throwable =
        when (this) {
            is OutOfMemoryError -> UserFacingException(
                R.string.error_extract_memory,
                cause = this,
            )

            is org.apache.commons.compress.MemoryLimitException -> UserFacingException(
                R.string.error_seven_zip_memory,
                memoryNeededInKb / 1024,
                cause = this,
            )

            else -> this
        }

    companion object {
        private const val MB = 1024L * 1024

        /** Safety margin so the volume is not filled to the last byte. */
        private const val SPACE_MARGIN_BYTES = 64L * MB
        private const val BACKUP_SUFFIX = ".thor-backup"
        private const val TRANSACTION_SUFFIX = ".txn"
        private const val TRANSACTION_TEMP_SUFFIX = ".txn.tmp"
        private const val PARTIAL_RETENTION_MILLIS = 24L * 60 * 60 * 1000

        private const val JOURNAL_KIND = "kind"
        private const val JOURNAL_STAGED_NAME = "stagedName"
        private const val JOURNAL_TARGET_PATH = "targetPath"
        private const val JOURNAL_SOURCE_PATH = "sourcePath"
    }

    private enum class TransactionKind(val id: String) {
        EXTRACT("extract"),
        MOVE("move"),
    }

    private data class StagedTarget(
        val target: File,
        val staged: File,
        val journal: File,
        var backup: File? = null,
        var committed: Boolean = false,
    )

    private data class PreparedMove(
        val source: File,
        val transaction: StagedTarget,
        var sourceMovedToStage: Boolean = false,
    )
}
