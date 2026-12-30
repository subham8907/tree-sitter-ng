package org.treesitter.build

import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.file.Directory
import org.gradle.api.file.RegularFile
import org.gradle.internal.impldep.org.apache.tools.tar.TarEntry

import java.nio.file.FileSystems
import java.nio.file.FileVisitOption
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.PathMatcher
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream

abstract class Utils {
    static String libExt(String target){
        if(target.contains("windows")){
            return "dll"
        }else if(target.contains("linux") || target.contains("android")){
            return "so"
        }else if(target.contains("macos")){
            return "dylib"
        }else{
            throw new GradleException("Does not support $target")
        }
    }

    static Directory jniOutDir(Project project){
        return project.layout.projectDirectory.dir("src/main/resources/lib")
    }

    static RegularFile jniOutFile(Project project, String target, String name){
        String ext = libExt(target)
        return jniOutDir(project).file("$target-$name.$ext")
    }

    static void downloadFile(URL url, File dest, String accept = "application/zip"){
        url.openConnection().with { conn ->
            conn.setRequestProperty("User-Agent", "Mozilla/5.0")
            conn.setRequestProperty("Accept", accept)
            conn.setConnectTimeout(30000)
            conn.setReadTimeout(30000)
            dest.withOutputStream { output ->
                conn.inputStream.withCloseable { input ->
                    output << input
                }
            }
        }
    }

    static void downloadFile(String url, File dest, String accept = "application/zip"){
        downloadFile(new URL(url), dest, accept)
    }

    static unzipFile(File zipFile, File outputDir) {
        if (!outputDir.exists()) {
            outputDir.mkdirs()
        }
        ZipInputStream zipInputStream = new ZipInputStream(new FileInputStream(zipFile))
        ZipEntry entry
        while ((entry = zipInputStream.nextEntry) != null) {
            File outputFile = new File(outputDir, entry.name)
            if (entry.isDirectory()) {
                outputFile.mkdirs()
            } else {
                outputFile.withOutputStream {output -> {
                    output << zipInputStream
                }}
            }
            zipInputStream.closeEntry()
        }
        zipInputStream.close()
    }

    static unzipTar(File tarFile, File outputDir){
        String name = tarFile.name.toLowerCase()
        FileInputStream fileInputStream = new FileInputStream(tarFile)
        InputStream compressorInputStream
        if (name.endsWith(".tar.gz") || name.endsWith(".tgz")) {
            compressorInputStream = new GzipCompressorInputStream(fileInputStream)
        } else if (name.endsWith(".tar.xz")) {
            compressorInputStream = new XZCompressorInputStream(fileInputStream)
        } else {
            fileInputStream.close()
            throw new GradleException("Only .tar.gz, .tgz, and .tar.xz files are supported")
        }
        TarArchiveInputStream tarInputStream = new TarArchiveInputStream(compressorInputStream)
        TarArchiveEntry entry
        while ((entry = tarInputStream.nextEntry) != null) {
            File outputFile = new File(outputDir, entry.name)
            if (entry.isDirectory()) {
                outputFile.mkdirs()
            } else {
                outputFile.withOutputStream {output -> {
                    output << tarInputStream
                }}
            }
        }
        tarInputStream.close()
    }

    static unzipArchive(File archive, File outputDir) {
        if (archive.name.endsWith(".zip")) {
            unzipFile(archive, outputDir)
        } else if (archive.name.endsWith(".tar.gz") || archive.name.endsWith(".tgz") || archive.name.endsWith(".tar.xz")) {
            unzipTar(archive, outputDir)
        } else {
            throw new GradleException("Unsupported archive format: ${archive.name}")
        }
    }

    /** Newer phones only load libraries that are aligned to pages of 16 KB. */
    static final List<String> ANDROID_FLAGS = ["-g0", "-w", "-fPIC", "-shared", "-Wl,-s", "-Wl,-z,max-page-size=16384"]

    static File androidCompiler(Project project, String target = "aarch64-linux-android") {
        if (!target.contains("android")) {
            throw new GradleException("Only Android targets are supported: $target")
        }
        def osName = System.getProperty("os.name").toLowerCase(Locale.ROOT)
        def windows = osName.contains("win")
        def hostTag = windows ? "windows-x86_64" : osName.contains("mac") ? "darwin-x86_64" : "linux-x86_64"
        def apiLevel = project.findProperty("androidApiLevel") ?: "21"
        def compiler = new File(
                androidNdkDir(project),
                "toolchains/llvm/prebuilt/${hostTag}/bin/aarch64-linux-android${apiLevel}-clang${windows ? ".cmd" : ""}"
        )
        if (!compiler.exists()) {
            throw new GradleException("Android compiler not found: ${compiler}. Set ANDROID_NDK_HOME or ANDROID_NDK_ROOT.")
        }
        return compiler
    }

    private static File androidNdkDir(Project project) {
        def task = project.rootProject.tasks.named("downloadAndroidNdk").get()
        def ndk = task.findInstalledAndroidNdkDir() ?: task.androidNdkHome.asFile
        if (!ndk.exists()) {
            throw new GradleException("Android NDK not found. Set ANDROID_NDK_HOME, ANDROID_NDK_ROOT, ANDROID_HOME, or ANDROID_SDK_ROOT, or run the downloadAndroidNdk task.")
        }
        return ndk
    }
}
