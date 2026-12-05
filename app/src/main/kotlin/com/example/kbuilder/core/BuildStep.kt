package com.example.kbuilder.core

import android.content.Context
import java.io.File

/** 构建步骤卡片：SukiSU / SUSFS / KPM / 自定义脚本 / 编译内核 / AnyKernel3 打包。 */
data class BuildStep(
    val id: String,
    val label: String,
    val kind: String,
    val scriptPath: String? = null,
    val movable: Boolean = true,
    val removable: Boolean = true,
) {
    val isCompile: Boolean get() = kind == "compile"
    val isAk3: Boolean get() = kind == "ak3"

    /** 编译卡与打包卡语义固定，不允许改名。 */
    val renamable: Boolean get() = kind != "compile" && kind != "ak3"
}

object BuildSteps {

    private const val FILE = "build-steps.txt"

    val compileStep = BuildStep(
        id = "compile",
        label = "编译内核",
        kind = "compile",
        movable = true,
        removable = false,
    )

    val ak3Step = BuildStep(
        id = "ak3",
        label = "AnyKernel3 打包",
        kind = "ak3",
        movable = true,
        removable = true,
    )

    fun default(): List<BuildStep> = listOf(
        BuildStep("sukisu", "SukiSU (root 管理器)", "sukisu"),
        compileStep,
        ak3Step,
    )

    /** 读取步骤；编译卡不再固定末尾，顺序即执行顺序。 */
    fun load(context: Context): List<BuildStep> {
        val file = File(context.filesDir, FILE)
        val parsed = if (!file.exists()) {
            emptyList()
        } else {
            file.readLines().mapNotNull { line ->
                val p = line.split('|')
                if (p.size < 3 || p[0].isBlank()) {
                    null
                } else {
                    BuildStep(
                        p[0],
                        p[1],
                        p[2],
                        p.getOrNull(3)?.ifBlank { null },
                        p.getOrElse(4) { "1" } == "1",
                        p.getOrElse(5) { "1" } == "1",
                    )
                }
            }
        }
        if (parsed.isEmpty()) return default()
        // 旧数据可能没有编译卡，补在末尾；打包卡可由用户移除，不强制补回
        return if (parsed.any { it.isCompile }) parsed else parsed + compileStep
    }

    fun save(context: Context, steps: List<BuildStep>) {
        val file = File(context.filesDir, FILE)
        file.parentFile?.mkdirs()
        file.writeText(
            steps.joinToString("\n") {
                "${it.id}|${it.label}|${it.kind}|${it.scriptPath.orEmpty()}" +
                    "|${if (it.movable) 1 else 0}|${if (it.removable) 1 else 0}"
            },
        )
    }
}
