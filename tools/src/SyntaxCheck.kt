import org.jetbrains.kotlin.cli.common.messages.MessageCollector
import org.jetbrains.kotlin.cli.jvm.compiler.EnvironmentConfigFiles
import org.jetbrains.kotlin.cli.jvm.compiler.KotlinCoreEnvironment
import org.jetbrains.kotlin.com.intellij.openapi.util.Disposer
import org.jetbrains.kotlin.com.intellij.psi.PsiElement
import org.jetbrains.kotlin.com.intellij.psi.PsiErrorElement
import org.jetbrains.kotlin.com.intellij.psi.PsiFileFactory
import org.jetbrains.kotlin.config.CommonConfigurationKeys
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.idea.KotlinLanguage
import org.jetbrains.kotlin.psi.KtFile
import java.io.File

fun main(args: Array<String>) {
    val disposable = Disposer.newDisposable()
    val configuration = CompilerConfiguration().apply {
        put(CommonConfigurationKeys.MESSAGE_COLLECTOR_KEY, MessageCollector.NONE)
        put(CommonConfigurationKeys.MODULE_NAME, "syntaxcheck")
    }
    val env = KotlinCoreEnvironment.createForProduction(
        disposable, configuration, EnvironmentConfigFiles.JVM_CONFIG_FILES
    )
    val factory = PsiFileFactory.getInstance(env.project)

    var errors = 0
    var checked = 0
    args.forEach { path ->
        val file = File(path)
        val psi = factory.createFileFromText(file.name, KotlinLanguage.INSTANCE, file.readText())
        checked++
        collectErrors(psi) { element ->
            errors++
            val offset = element.textOffset
            val line = file.readText().substring(0, offset.coerceAtMost(file.length().toInt())).count { it == '\n' } + 1
            println("SYNTAX ERROR ${file.path}:$line  ${element.errorDescription}")
        }
    }
    println("checked $checked file(s), $errors syntax error(s)")
    Disposer.dispose(disposable)
    if (errors > 0) System.exit(1)
    System.exit(0)
}

private fun collectErrors(element: PsiElement, onError: (PsiErrorElement) -> Unit) {
    if (element is PsiErrorElement) onError(element)
    element.children.forEach { collectErrors(it, onError) }
}
