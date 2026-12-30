package halotukozak.kettle.plugin.ir

import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.expressions.IrBlockBody
import org.jetbrains.kotlin.ir.expressions.IrCall
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.expressions.IrGetValue
import org.jetbrains.kotlin.ir.expressions.IrReturn
import org.jetbrains.kotlin.ir.util.kotlinFqName
import org.jetbrains.kotlin.ir.visitors.IrElementTransformerVoid
import org.jetbrains.kotlin.ir.visitors.transformChildrenVoid
import org.jetbrains.kotlin.name.FqName

/**
 * Whether this reified `suspend` function is nothing but `return f(a, b, Info(...))`: a call of an inline `suspend`
 * overload of its own name that passes every parameter on in order and adds one constructed argument, built either by
 * a constructor or by a parameterless inline reified function. Only the shape is
 * decided here, and only a host whose defaults are constants and whose added argument is built from class references,
 * `typeOf` and constants qualifies; whether the compiled host really is that delegation is decided after compilation,
 * from its bytes.
 */
internal fun IrSimpleFunction.delegatesToSiblingOverload(): Boolean {
    val call = ((body as? IrBlockBody)?.statements?.singleOrNull() as? IrReturn)?.value as? IrCall
    val arguments = call?.argumentsByParameter?.map { (_, argument) -> argument }
    return call != null && isSuspend && typeParameters.any { it.isReified } && call.callsInlineSiblingOf(this) &&
        arguments != null && arguments.none { it == null } && arguments.passOnAndAddEvidence(regularParameters) &&
        regularParameters.all { it.hasConstantDefault() }
}

private fun IrCall.callsInlineSiblingOf(host: IrSimpleFunction): Boolean = symbol.owner.let {
    it != host && it.name == host.name && it.isInline && it.isSuspend
}

private fun List<IrExpression?>.passOnAndAddEvidence(parameters: List<IrValueParameter>): Boolean {
    val (passedOn, added) = partition { it is IrGetValue }
    val extra = added.singleOrNull()
    val isEvidence = when (extra) {
        is IrConstructorCall -> extra.isBuiltFromEvidenceOnly()
        is IrCall -> extra.isEvidenceFactory()
        else -> false
    }
    return isEvidence && passedOn.map { (it as IrGetValue).symbol.owner } == parameters
}

private fun IrCall.isEvidenceFactory(): Boolean = symbol.owner.let { callee ->
    callee.isInline && !callee.isSuspend && callee.typeParameters.any { it.isReified } &&
        callee.regularParameters.isEmpty()
}

private fun IrValueParameter.hasConstantDefault(): Boolean =
    defaultValue?.expression.let { it == null || it.holdsOnlyEvidence(allowTypeOf = false) }

private fun IrConstructorCall.isBuiltFromEvidenceOnly(): Boolean {
    val scan = EvidenceOnlyScan(allowTypeOf = true)
    transformChildrenVoid(scan)
    return !scan.hasOtherWork
}

private fun IrExpression.holdsOnlyEvidence(allowTypeOf: Boolean): Boolean {
    val scan = EvidenceOnlyScan(allowTypeOf)
    val isWork = this is IrCall || this is IrConstructorCall || this is IrGetValue
    if (!isWork) transformChildrenVoid(scan)
    return !isWork && !scan.hasOtherWork
}

private class EvidenceOnlyScan(private val allowTypeOf: Boolean) : IrElementTransformerVoid() {
    var hasOtherWork = false
        private set

    override fun visitCall(expression: IrCall): IrExpression {
        if (!allowTypeOf || expression.symbol.owner.kotlinFqName != TYPE_OF) hasOtherWork = true
        return super.visitCall(expression)
    }

    override fun visitConstructorCall(expression: IrConstructorCall): IrExpression {
        hasOtherWork = true
        return super.visitConstructorCall(expression)
    }

    override fun visitGetValue(expression: IrGetValue): IrExpression {
        hasOtherWork = true
        return super.visitGetValue(expression)
    }
}

private val TYPE_OF = FqName("kotlin.reflect.typeOf")
