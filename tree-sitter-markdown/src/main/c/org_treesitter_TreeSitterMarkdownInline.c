#include <jni.h>
void *tree_sitter_markdown_inline();
/*
 * Class:     org_treesitter_TreeSitterMarkdownInline
 * Method:    tree_sitter_markdown_inline
 * Signature: ()J
 */
JNIEXPORT jlong JNICALL Java_org_treesitter_TreeSitterMarkdownInline_tree_1sitter_1markdown_1inline
  (JNIEnv *env, jclass clz){
   return (jlong) tree_sitter_markdown_inline();
}
