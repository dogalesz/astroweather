import org.jetbrains.kotlin.cli.common.messages.MessageCollector
import org.jetbrains.kotlin.cli.jvm.compiler.EnvironmentConfigFiles
import org.jetbrains.kotlin.cli.jvm.compiler.KotlinCoreEnvironment
import org.jetbrains.kotlin.com.intellij.openapi.util.Disposer
import org.jetbrains.kotlin.com.intellij.psi.PsiElement
import org.jetbrains.kotlin.com.intellij.psi.PsiFileFactory
import org.jetbrains.kotlin.config.CommonConfigurationKeys
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.idea.KotlinLanguage
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtQualifiedExpression
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtObjectDeclaration
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtTypeAlias
import org.jetbrains.kotlin.psi.KtLambdaArgument
import org.jetbrains.kotlin.psi.KtValueArgument
import java.io.File

/**
 * Cross-file consistency checks that a compiler would give us for free, for the
 * part of the codebase the offline harness cannot type-check (anything touching
 * Compose or the Android framework).
 *
 * Two checks, both chosen because they are the failure modes that editing across
 * many Compose files actually produces, and both written to stay silent unless
 * they are sure:
 *
 *  1. Call-site arity/naming: when a call names a function this project declares
 *     exactly once, every named argument must match a parameter, and every
 *     parameter without a default must be supplied.
 *  2. Missing imports: a reference to a top-level symbol declared exactly once
 *     elsewhere in the project, from a file in a different package that does not
 *     import it.
 */

private class Declaration(
    val name: String,
    val packageName: String,
    val file: String,
    val parameters: List<Parameter>?,
)

private class Parameter(val name: String, val hasDefault: Boolean, val isVararg: Boolean)

fun main(args: Array<String>) {
    val disposable = Disposer.newDisposable()
    val configuration = CompilerConfiguration().apply {
        put(CommonConfigurationKeys.MESSAGE_COLLECTOR_KEY, MessageCollector.NONE)
        put(CommonConfigurationKeys.MODULE_NAME, "symbolcheck")
    }
    val environment = KotlinCoreEnvironment.createForProduction(
        disposable, configuration, EnvironmentConfigFiles.JVM_CONFIG_FILES
    )
    val factory = PsiFileFactory.getInstance(environment.project)

    val files = args.map { File(it) }
    val parsed: List<Pair<File, KtFile>> = files.map { file ->
        file to factory.createFileFromText(
            file.name, KotlinLanguage.INSTANCE, file.readText()
        ) as KtFile
    }

    // Top-level declarations, indexed by simple name. Names declared more than
    // once are dropped: without a resolver we cannot tell overloads apart.
    val byName = mutableMapOf<String, MutableList<Declaration>>()
    parsed.forEach { (file, ktFile) ->
        val packageName = ktFile.packageFqName.asString()
        ktFile.declarations.forEach { declaration ->
            val name = declaration.name ?: return@forEach
            val parameters = when (declaration) {
                is KtNamedFunction -> declaration.valueParameters.map {
                    Parameter(
                        name = it.name ?: "",
                        hasDefault = it.hasDefaultValue(),
                        isVararg = it.isVarArg,
                    )
                }
                else -> null
            }
            if (declaration is KtNamedFunction || declaration is KtClass ||
                declaration is KtObjectDeclaration || declaration is KtProperty ||
                declaration is KtTypeAlias
            ) {
                byName.getOrPut(name) { mutableListOf() }
                    .add(Declaration(name, packageName, file.path, parameters))
            }
        }
    }
    val unique = byName.filterValues { it.size == 1 }.mapValues { it.value.first() }

    var problems = 0
    parsed.forEach { (file, ktFile) ->
        val packageName = ktFile.packageFqName.asString()
        val importedNames = ktFile.importDirectives.mapNotNull { directive ->
            directive.aliasName ?: directive.importedFqName?.shortName()?.asString()
        }.toSet()
        // Simple name -> the package it was imported from, so a name this project
        // also declares is not confused with a library's identically named one.
        val importedFrom = ktFile.importDirectives
            .filter { it.aliasName == null && !it.isAllUnder }
            .mapNotNull { directive ->
                val fq = directive.importedFqName ?: return@mapNotNull null
                fq.shortName().asString() to fq.parent().asString()
            }
            .toMap()
        val starImports = ktFile.importDirectives
            .filter { it.isAllUnder }
            .mapNotNull { it.importedFqName?.asString() }
            .toSet()
        // A star import from outside the project can bring in any name, so we
        // cannot tell a project symbol from a library one in that file.
        val hasExternalStarImport = starImports.any { !it.startsWith("com.astroweather") }
        // Every name bound anywhere inside this file: parameters, locals, members,
        // loop variables. A reference to one of these is never a missing import.
        val localNames = mutableSetOf<String>()
        collect(ktFile) { element ->
            when (element) {
                is KtNamedFunction -> {
                    element.name?.let(localNames::add)
                    element.valueParameters.forEach { it.name?.let(localNames::add) }
                }
                is KtProperty -> element.name?.let(localNames::add)
                is KtClass -> element.name?.let(localNames::add)
                is KtObjectDeclaration -> element.name?.let(localNames::add)
                else -> Unit
            }
        }

        // ---- check 1: call sites against the declaration we can see ----
        collect(ktFile) { element ->
            if (element !is KtCallExpression) return@collect
            val callee = (element.calleeExpression as? KtNameReferenceExpression)
                ?.getReferencedName() ?: return@collect
            // Members reached through a receiver are resolved elsewhere.
            val callParent = element.parent
            if (callParent is KtQualifiedExpression && callParent.selectorExpression == element) {
                return@collect
            }
            val declaration = unique[callee] ?: return@collect
            val parameters = declaration.parameters ?: return@collect
            // Only judge a call we are certain binds to this declaration: the
            // file imports it by name, or declares it in the same package.
            val bindsHere = declaration.packageName == packageName ||
                importedFrom[callee] == declaration.packageName
            if (!bindsHere) return@collect
            if (parameters.any { it.isVararg }) return@collect

            // A trailing lambda is itself a KtValueArgument, so it must be excluded
            // from the positional count or it is counted twice.
            val arguments = element.valueArguments
                .filterIsInstance<KtValueArgument>()
                .filter { it !is KtLambdaArgument }
            val named = arguments.mapNotNull { it.getArgumentName()?.asName?.asString() }
            val positional = arguments.count { it.getArgumentName() == null }
            val trailing = element.lambdaArguments.size

            named.forEach { argumentName ->
                if (parameters.none { it.name == argumentName }) {
                    println(
                        "${file.path}: call to $callee has no parameter named " +
                            "'$argumentName' (declared in ${declaration.file})"
                    )
                    problems++
                }
            }
            if (positional + trailing > parameters.size) {
                println(
                    "${file.path}: call to $callee passes ${positional + trailing} " +
                        "positional argument(s) but it declares ${parameters.size} parameter(s)"
                )
                problems++
            }
            val supplied = named.toMutableSet()
            parameters.take(positional).forEach { supplied.add(it.name) }
            if (trailing > 0) parameters.lastOrNull()?.let { supplied.add(it.name) }
            parameters.filter { !it.hasDefault && it.name !in supplied }.forEach { missing ->
                println(
                    "${file.path}: call to $callee does not supply required " +
                        "parameter '${missing.name}' (declared in ${declaration.file})"
                )
                problems++
            }
        }

        // ---- check 2: references to project symbols that are not imported ----
        collect(ktFile) { element ->
            if (element !is KtNameReferenceExpression) return@collect
            // Skip the right-hand side of a qualified access: that is a member.
            if (hasExternalStarImport) return@collect
            val parent = element.parent
            if (parent is KtQualifiedExpression && parent.selectorExpression == element) {
                return@collect
            }
            val name = element.getReferencedName()
            val declaration = unique[name] ?: return@collect
            if (declaration.packageName == packageName) return@collect
            if (name in importedNames) return@collect
            // A nested reference such as Outer.Inner is resolved by its qualifier,
            // whether it appears as a type, a value, or the callee of a call.
            if (previousMeaningfulTextIsDot(element)) return@collect
            if (isQualifiedSelector(element)) return@collect
            if (declaration.packageName in starImports) return@collect
            if (name in localNames) return@collect
            println(
                "${file.path}: '$name' is declared in ${declaration.packageName} " +
                    "but this file neither imports it nor shares its package"
            )
            problems++
        }
    }

    println("checked ${files.size} file(s), $problems cross-file problem(s)")
    Disposer.dispose(disposable)
    if (problems > 0) System.exit(1)
}

/**
 * True when [element] is what a qualified expression selects, including when it
 * is the callee of a call: in `Outer.Inner(x)` the name `Inner` is reached
 * through `Outer` and is not a top-level reference.
 */
private fun isQualifiedSelector(element: PsiElement): Boolean {
    var node: PsiElement = element
    while (true) {
        val parent = node.parent
        if (parent is KtCallExpression && parent.calleeExpression == node) {
            node = parent
            continue
        }
        return parent is KtQualifiedExpression && parent.selectorExpression == node
    }
}

/** True when the token before [element], ignoring whitespace, is a dot. */
private fun previousMeaningfulTextIsDot(element: PsiElement): Boolean {
    var sibling = element.prevSibling
    while (sibling != null && sibling.text.isBlank()) {
        sibling = sibling.prevSibling
    }
    return sibling?.text == "."
}

private fun collect(element: PsiElement, action: (PsiElement) -> Unit) {
    action(element)
    element.children.forEach { collect(it, action) }
}
