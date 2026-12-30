

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.Directory
import org.gradle.api.file.FileCollection
import org.gradle.api.file.RegularFile
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputFiles
import org.gradle.api.tasks.TaskAction
import org.treesitter.build.Utils

class BuildNativeTask extends DefaultTask{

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

    /** Fully optimizing a parser, a function with thousands of branches, can take minutes. */
    @Input
    String optimization = "-O1"

    @InputFiles
    FileCollection additionalCFiles = project.files()

    @InputFiles
    List<Directory> additionalIncludeDirs = []

    @Input
    List<String> getTargets(){
        def props = (String) project.rootProject.properties.get("treeSitterTargets")
        if(props == null){
            throw new GradleException("Can't find `treeSitterTargets` in gradle.properties")
        }
        props.split(",").collect() { target ->
            target.trim()
        }
    }

    @Input
    String getLibVersion(){
        return project.property("libVersion")
    }

    @InputDirectory
    Directory getSrcDir(){
        def srcDirName = "$libName-$libVersion"
        return downloadDir.dir(srcDirName)
    }

    @Internal
    Directory getDownloadDir(){
        return project.layout.buildDirectory.dir(project.name).get()
    }

    @Input
    String getLibName(){
        return project.name
    }

    @Internal
    Directory getJniOutDir(){
        return project.layout.projectDirectory.dir("src/main/resources/lib")
    }

    @OutputFiles
    FileCollection getJniLibFiles(){
        def props = (String) project.rootProject.properties.get("treeSitterTargets")
        if(props == null){
            throw new GradleException("Can't find `treeSitterTargets` in gradle.properties")
        }
        def files = targets.collect() { target ->
            jniOutDir.file("$target-$libName.${libExt(target)}")
        }
        return project.files(files)
    }


    @Internal
    Directory getJniCDir(){
        project.layout.projectDirectory.dir("src/main/c")
    }

    @InputFiles
    FileCollection getJniSourceFiles(){
        return jniCDir.asFileTree.matching {
            include("*.c")
            include("*.h")
        }
    }

    @Internal
    FileCollection getJniCFiles(){
        return jniCDir.asFileTree.matching {
            include("*.c")
        }
    }

    @InputFiles
    FileCollection getParserSourceFiles(){
        srcDir.dir("src").asFileTree.matching {
            include("**/*.c")
            include("**/*.h")
            include("**/*.cpp")
        }
    }

    @Internal
    FileCollection getParserCFiles(){
        srcDir.dir("src").asFileTree.matching {
            include("**/*.c")
            include("**/*.cpp")
        }
    }


    RegularFile jniOutFile(String target, String name){
        String ext = libExt(target)
        return jniOutDir.file("$target-$name.$ext")
    }

    BuildNativeTask(){
        description = "Build parser native modules"
        group = "build"
    }

    @TaskAction
    def buildNative() {
        jniOutDir.asFile.mkdirs()
        targets.each {target ->
            def jniOutFile = Utils.jniOutFile(project, target, libName)

            def cmd = []
            cmd.add(Utils.androidCompiler(project, target))
            cmd.addAll(Utils.ANDROID_FLAGS)
            cmd.add(optimization)
            cmd.addAll([
                    "-fno-sanitize=undefined",
                    "-I", srcDir,
                    "-I", srcDir.dir("lib/include"),
                    "-o", jniOutFile
            ])
            additionalIncludeDirs.forEach { f ->
                cmd.add("-I")
                cmd.add(f)
            }
            cmd.addAll(jniCFiles)
            cmd.addAll(parserCFiles)
            cmd.addAll(additionalCFiles)
            project.providers.exec {
                workingDir jniCDir
                commandLine(cmd)
            }.result.get()
        }
    }
}
