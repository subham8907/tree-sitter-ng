# Tree Sitter NG
Next generation Tree Sitter Java binding.

This fork has only what [Cedar Editor](https://github.com/subham8907/Cedar-Editor) needs: the Java binding and the parsers of 145 languages, for 64-bit ARM Android.

# Building
```bash
./gradlew buildNative
```
The libraries go to `src/main/resources/lib` of each module, and those of `tree-sitter-languages` to its
`build/native`. They are not checked in.

# Many languages in one module
`tree-sitter-languages` builds the 120 grammars that its `grammars.tsv` lists, a library for each. It downloads
their sources and checks them against the checksums in the list. To add a language, add a line there.

```java
TSLanguage yaml = TreeSitterGrammars.load("yaml");
```

# Example
```java
// imports are omitted
class Main {
    public static void main(String[] args) {
        TSParser parser = new TSParser();
        // Use `TSLanguage.load` instead if you would like to load parsers as shared object(.so, .dylib, or .dll).
        // TSLanguage.load("path/to/languane/shared/object", "tree_sitter_some_lang");
        TSLanguage json = new TreeSitterJson();
        parser.setLanguage(json);
        TSTree tree = parser.parseString(null, "[1, null]");
        TSNode rootNode = tree.getRootNode();
        TSNode arrayNode = rootNode.getNamedChild(0);
        TSNode numberNode = arrayNode.getNamedChild(0);
    }
}
```

# Features
- 100% [Tree Sitter API](https://github.com/tree-sitter/tree-sitter/blob/master/lib/include/tree_sitter/api.h) coverage.
- Native builds compiled with the Android NDK.
- Built-in official parsers.
- Load parsers as [shared object](https://tree-sitter.github.io/tree-sitter/cli/build.html) from disk.

# Supported CPUs and OSes
- aarch64-linux-android

# Android native builds
Android native builds use the Android NDK compiler. If `ANDROID_NDK_HOME`, `ANDROID_NDK_ROOT`, `ANDROID_HOME`, or `ANDROID_SDK_ROOT` points to an installed NDK, the build uses it. Otherwise, Gradle downloads the NDK version configured by `androidNdkVersion` in `gradle.properties` into the root `build/android-ndk` directory.

# Parsers with a module of their own

- `tree-sitter-agda`
- `tree-sitter-bash`
- `tree-sitter-c`
- `tree-sitter-c-sharp`
- `tree-sitter-cpp`
- `tree-sitter-css`
- `tree-sitter-embedded-template`
- `tree-sitter-go`
- `tree-sitter-haskell`
- `tree-sitter-html`
- `tree-sitter-java`
- `tree-sitter-javascript`
- `tree-sitter-json`
- `tree-sitter-julia`
- `tree-sitter-kotlin`
- `tree-sitter-markdown`
- `tree-sitter-php`
- `tree-sitter-python`
- `tree-sitter-regex`
- `tree-sitter-ruby`
- `tree-sitter-rust`
- `tree-sitter-scala`
- `tree-sitter-tsx`
- `tree-sitter-typescript`
- `tree-sitter-verilog`

# API Tour
```java

class Main {
    public static void main(String[] args) {
        String jsonSource = "[1, null]";
        TSParser parser = new TSParser();
        TSLanguage json = new TreeSitterJson();
        // set language parser
        parser.setLanguage(json);
        // parser with string input
        parser.parseString(null, jsonSource);
        parser.reset();
        // or parser with encoding
        parser.parseStringEncoding(null, JSON_SRC, TSInputEncoding.TSInputEncodingUTF8);
        parser.reset();
        // or parser with custom reader
        byte[] buffer = new byte[1024];
        TSReader reader = (buf, offset, position) -> {
            if(offset >= jsonSource.length()){
                return 0;
            }
            ByteBuffer charBuffer = ByteBuffer.wrap(buf);
            charBuffer.put(jsonSource.getBytes());
            return jsonSource.length();
        };
        TSTree tree = parser.parse(buffer, null, reader, TSInputEncoding.TSInputEncodingUTF8);
        // traverse the AST tree with DOM like APIs
        TSNode rootNode = tree.getRootNode();
        TSNode arrayNode = rootNode.getNamedChild(0);
        // or travers the AST with cursor
        TSTreeCursor rootCursor = new TSTreeCursor(rootNode);
        rootCursor.gotoFirstChild();
        // or query the AST with S-expression
        TreeSitterQuery query = new TSQuery(json, "((document) @root)");
        TSQueryCursor cursor = new TSQueryCursor();
        cursor.exec(query, rootNode);
        SQueryMatch match = new TSQueryMatch();
        while(cursor.nextMatch(match)){
            // do something with the match
        }
        // debug the parser with a logger
        TSLogger logger = (type, message) -> {
            System.out.println(message);
        };
        parser.setLogger(logger);
        // or output the AST tree as DOT graph
        File dotFile = File.createTempFile("json", ".dot");
        parser.printDotGraphs(dotFile);
    }
}

```
