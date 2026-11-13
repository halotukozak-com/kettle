package halotukozak.kettle.plugin.ir

import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.expressions.IrCall
import org.jetbrains.kotlin.ir.expressions.IrClassReference
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.expressions.IrFunctionReference
import org.jetbrains.kotlin.ir.expressions.IrTypeOperatorCall
import org.jetbrains.kotlin.ir.symbols.IrTypeParameterSymbol
import org.jetbrains.kotlin.ir.types.IrSimpleType
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.classifierOrNull
import org.jetbrains.kotlin.ir.types.typeOrNull
import org.jetbrains.kotlin.ir.visitors.IrElementTransformerVoid
import org.jetbrains.kotlin.ir.visitors.transformChildrenVoid

/**
 * Whether this function's compiled host will call `Intrinsics.reifiedOperationMarker`, decided from the IR
 * body because the compiled bytes do not exist yet at extraction time. `null` for a function with no
 * reified type parameter and for one whose body is not visible; those count as marker-bearing downstream.
 *
 * A marker is only emitted when a reified parameter is used reifiedly: as the operand of a type operator
 * (`is`, `as`), in a class reference, or passed to a callee that itself has reified type parameters
 * (`typeOf`, a delegating inline call). Any such use, or any call to a reified function at all, answers
 * `true`; everything else answers `false`.
 */
internal val IrSimpleFunction.hostHoldsReifiedMarker: Boolean?
    get() {
        val reified = typeParameters.filter { it.isReified }.map { it.symbol }.toSet()
        if (reified.isEmpty() || body == null) return null
        val scan = ReifiedUseScan(reified)
        transformChildrenVoid(scan)
        return scan.found
    }

private class ReifiedUseScan(private val reified: Set<IrTypeParameterSymbol>) : IrElementTransformerVoid() {
    var found = false
        private set

    override fun visitTypeOperator(expression: IrTypeOperatorCall): IrExpression {
        found = found || expression.typeOperand.mentionsReified
        return super.visitTypeOperator(expression)
    }

    override fun visitClassReference(expression: IrClassReference): IrExpression {
        found = found || expression.classType.mentionsReified
        return super.visitClassReference(expression)
    }

    override fun visitCall(expression: IrCall): IrExpression {
        found = found || expression.symbol.owner.hasReifiedTypeParameter
        return super.visitCall(expression)
    }

    override fun visitConstructorCall(expression: IrConstructorCall): IrExpression {
        found = found || expression.symbol.owner.hasReifiedTypeParameter
        return super.visitConstructorCall(expression)
    }

    override fun visitFunctionReference(expression: IrFunctionReference): IrExpression {
        found = found || expression.symbol.owner.hasReifiedTypeParameter
        return super.visitFunctionReference(expression)
    }

    private val IrFunction.hasReifiedTypeParameter: Boolean
        get() = typeParameters.any { it.isReified }

    private val IrType.mentionsReified: Boolean
        get() = classifierOrNull in reified || (this as? IrSimpleType)?.arguments.orEmpty().any {
            it.typeOrNull?.mentionsReified == true
        }
}
