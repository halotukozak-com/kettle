@file:OptIn(ExperimentalUnicodeApi::class)

package kettle.sample

import kotlin.text.unicode.CodePoint
import kotlin.text.unicode.ExperimentalUnicodeApi

fun first(): CodePoint = CodePoint('a'.code)
fun last(): CodePoint = CodePoint('e'.code)
