# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

This is a Java binding for [Tree Sitter](https://github.com/tree-sitter/tree-sitter) - a parser generator tool and an incremental parsing library. The project provides 100% API coverage for the Tree Sitter C library.

## Commands

```bash
# Build the native libraries
./gradlew buildNative

# Build one of them
./gradlew :tree-sitter-json:buildNative
```

## Architecture

### Multi-Project Structure
- **`tree-sitter`** - Core library containing JNI bindings to the native Tree Sitter library
- **`tree-sitter-{lang}`** - Individual language parser bindings (json, c, cpp, rust, javascript, typescript, etc.)
- **`tree-sitter-languages`** - 120 more languages, listed in `grammars.tsv` and built by `BuildGrammarsTask`

### Core Components

**JNI Layer** (`tree-sitter/src/main/java/org/treesitter/`)
- `TSParser` - Main parser class with native methods
- `TSLanguage` - Abstract base for language bindings
- `TSNode` - AST node representation
- `TSTree` - Parse tree
- `TSTreeCursor` - Cursor for tree traversal
- `TSQuery` / `TSQueryCursor` - Pattern matching on AST
- `NativeUtils` - Loads native libraries from classpath or filesystem

**Language Bindings** (e.g., `tree-sitter-json/src/main/java/org/treesitter/TreeSitterJson.java`)
- Each language has a single class extending `TSLanguage`
- Loads its native library in a static initializer

**Memory Management**
- Uses `CleanerRunner` for phantom-reachable cleanup of native resources
- Each `TSLanguage` subclass registers a cleanup action

### Native Library Build
- Uses the **Android NDK** compiler to build native shared libraries
- Native sources downloaded during build (`downloadSource` task)
- Built as part of `buildNative` task

### Supported Platforms
- aarch64-linux-android

### Language parser versioning
- Version is specified in sub-projects' gradle.properties file.
- New version can be obtained from Github's release page, e.g. https://github.com/tree-sitter/tree-sitter-python/releases
