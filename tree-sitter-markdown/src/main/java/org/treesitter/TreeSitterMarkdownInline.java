package org.treesitter;

import org.treesitter.utils.NativeUtils;

public class TreeSitterMarkdownInline extends TSLanguage {

    static {
        NativeUtils.loadLib("lib/tree-sitter-markdown");
    }
    private native static long tree_sitter_markdown_inline();

    public TreeSitterMarkdownInline() {
        super(tree_sitter_markdown_inline());
    }

    private TreeSitterMarkdownInline(long ptr) {
        super(ptr);
    }

    @Override
    public TSLanguage copy() {
        return new TreeSitterMarkdownInline(copyPtr());
    }
}
