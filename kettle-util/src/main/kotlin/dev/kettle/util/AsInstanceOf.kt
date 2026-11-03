package dev.kettle.util

/**
 * `this as? T`, as a postfix call -- avoids wrapping the cast in parentheses when chaining a safe call
 * right after it, e.g. `node.parent.asInstanceOf<IrClass>()?.typeParameters` instead of
 * `(node.parent as? IrClass)?.typeParameters`.
 */
inline fun <reified T> Any?.asInstanceOf(): T? = this as? T
