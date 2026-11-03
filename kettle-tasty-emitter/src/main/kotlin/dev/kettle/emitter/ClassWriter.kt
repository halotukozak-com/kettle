package dev.kettle.emitter

import dev.kettle.util.Name
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Handle
import org.objectweb.asm.Opcodes

/**
 * Name-based overloads of [ClassWriter]'s own String-based constant-pool `new*` helpers. These are
 * specific to [ClassWriter] -- unlike the visit* overloads in ClassVisitor.kt, they are not declared
 * on [org.objectweb.asm.ClassVisitor] and have no chain of visitors to apply to.
 */
fun ClassWriter.newClass(name: Name): Int = newClass(name.toString())

fun ClassWriter.newMethodType(methodDescriptor: Name): Int = newMethodType(methodDescriptor.toString())

fun ClassWriter.newModule(moduleName: Name): Int = newModule(moduleName.toString())

fun ClassWriter.newPackage(packageName: Name): Int = newPackage(packageName.toString())

fun ClassWriter.newHandle(
    tag: Int,
    owner: Name,
    name: Name,
    descriptor: Name,
    isInterface: Boolean = tag == Opcodes.H_INVOKEINTERFACE,
): Int = newHandle(tag, owner.toString(), name.toString(), descriptor.toString(), isInterface)

fun ClassWriter.newConstantDynamic(
    name: Name,
    descriptor: Name,
    bootstrapMethodHandle: Handle,
    vararg bootstrapMethodArguments: Any?,
): Int = newConstantDynamic(name.toString(), descriptor.toString(), bootstrapMethodHandle, *bootstrapMethodArguments)

fun ClassWriter.newInvokeDynamic(
    name: Name,
    descriptor: Name,
    bootstrapMethodHandle: Handle,
    vararg bootstrapMethodArguments: Any?,
): Int = newInvokeDynamic(name.toString(), descriptor.toString(), bootstrapMethodHandle, *bootstrapMethodArguments)

fun ClassWriter.newField(owner: Name, name: Name, descriptor: Name): Int =
    newField(owner.toString(), name.toString(), descriptor.toString())

fun ClassWriter.newMethod(owner: Name, name: Name, descriptor: Name, isInterface: Boolean): Int =
    newMethod(owner.toString(), name.toString(), descriptor.toString(), isInterface)

fun ClassWriter.newNameType(name: Name, descriptor: Name): Int = newNameType(name.toString(), descriptor.toString())
