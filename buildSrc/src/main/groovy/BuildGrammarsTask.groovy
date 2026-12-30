import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ArchiveOperations
import org.gradle.api.file.FileSystemOperations
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.treesitter.build.Utils

import javax.inject.Inject
import java.security.MessageDigest
import java.util.concurrent.Callable
import java.util.concurrent.Executors

/**
 * Builds a library for each grammar that grammars.tsv lists, so that opening one file does not load
 * the parsers of all languages. The parsers are downloaded and checked against their checksums.
 */
abstract class BuildGrammarsTask extends DefaultTask {

    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    File list

    /** Grammars without a package to download. */
    @InputDirectory
    @PathSensitive(PathSensitivity.RELATIVE)
    File vendored

    /** Scanners to use in place of a downloaded one that is broken. */
    @InputDirectory
    @PathSensitive(PathSensitivity.RELATIVE)
    File fixed

    @OutputDirectory
    File output

    /** The sources, and what each library was built from. */
    @Internal
    File work

    /** Downloads stay here, so that `clean` does not fetch them again. */
    @Internal
    File downloads

    @Inject
    abstract ArchiveOperations getArchives()

    @Inject
    abstract FileSystemOperations getFiles()

    BuildGrammarsTask() {
        group = "build"
        description = "Build the libraries of all listed grammars"
    }

    @TaskAction
    void build() {
        def rows = list.readLines().findAll { it && !it.startsWith("#") }.collect { it.split("\t", -1) }
        def compiler = Utils.androidCompiler(project)
        def expected = rows.collect { "libtree-sitter-${it[0]}.so".toString() } as Set
        output.listFiles().findAll { !(it.name in expected) }.each { it.delete() }
        inParallel(rows.findAll { it[3] != "vendored" }.unique { it[4] }) { row -> unpack(row[3], row[4]) }
        inParallel(rows) { row -> compile(row, compiler) }
    }

    protected static void inParallel(Collection items, Closure action) {
        def pool = Executors.newFixedThreadPool(Runtime.runtime.availableProcessors())
        try {
            pool.invokeAll(items.collect { item -> { -> action(item) } as Callable }).each { it.get() }
        } finally {
            pool.shutdownNow()
        }
    }

    protected void compile(String[] row, File compiler) {
        def (id, symbol, sources, download, sha256) = row
        def root = download == "vendored" ? new File(vendored, id) : new File(work, "sources/$sha256")
        def folder = new File(root, sources)
        def parser = new File(folder, "parser.c")
        if (!parser.isFile()) throw new GradleException("$id has no parser in $folder")
        // The arborium packages keep the scanner next to the folder of the parser.
        def scanner = [new File(fixed, id), folder, folder.parentFile].collect { new File(it, "scanner.c") }.find { it.isFile() }

        def library = new File(output, "libtree-sitter-${id}.so")
        def command = [compiler.path, *Utils.ANDROID_FLAGS, "-O1", "-Wl,-soname,${library.name}", "-I", folder.path,
                       "-o", library.path, parser.path, *(scanner ? [scanner.path] : [])]*.toString()
        def digest = MessageDigest.getInstance("SHA-256")
        digest.update(command.join(" ").bytes)
        [folder, scanner].findAll().each { source ->
            def tree = []
            source.isFile() ? tree.add(source) : source.eachFileRecurse { if (it.isFile()) tree.add(it) }
            tree.sort { it.path }.each { digest.update(it.bytes) }
        }
        def key = digest.digest().encodeHex().toString()
        def stamp = new File(work, "built/$id")
        if (library.isFile() && stamp.isFile() && stamp.text == key) return

        def process = new ProcessBuilder(command).redirectErrorStream(true).start()
        def log = process.inputStream.text
        if (process.waitFor() != 0) throw new GradleException("Could not build $id:\n$log")
        stamp.parentFile.mkdirs()
        stamp.text = key
    }

    /** Only the C sources, without the folder that holds the whole archive. */
    protected void unpack(String url, String sha256) {
        def target = new File(work, "sources/$sha256")
        def done = new File(target, ".unpacked")
        if (done.exists()) return
        def archive = fetch(url, sha256)
        files.copy {
            from(archives.tarTree(archives.gzip(archive)))
            include("**/*.c", "**/*.h", "**/*.inc")
            eachFile { it.path = it.path.substring(it.path.indexOf("/") + 1) }
            includeEmptyDirs = false
            into(target)
        }
        done.text = ""
    }

    protected File fetch(String url, String sha256) {
        def file = new File(downloads, "${sha256}.tar.gz")
        if (file.isFile() && checksum(file) == sha256) return file
        downloads.mkdirs()
        IOException failure = null
        for (attempt in 0..2) {
            if (attempt > 0) Thread.sleep(2000L * attempt)
            try {
                Utils.downloadFile(url, file, "*/*")
            } catch (IOException error) {
                failure = error
                continue
            }
            def actual = checksum(file)
            if (actual == sha256) return file
            file.delete()
            throw new GradleException("$url has the checksum $actual, not $sha256")
        }
        throw new GradleException("Could not download $url", failure)
    }

    protected static String checksum(File file) {
        return MessageDigest.getInstance("SHA-256").digest(file.bytes).encodeHex().toString()
    }
}
