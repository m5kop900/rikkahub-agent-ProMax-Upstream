package me.rerere.workspace

import java.io.File
import java.util.UUID

data class WorkspaceBindMount(
    val source: File,
    val target: String,
    /** AI 写入该目录时免强制审批 */
    val writable: Boolean = false,
) {
    init {
        require(target.startsWith("/")) { "Bind mount target must be absolute: $target" }
    }
}

class ProotShellRunner(
    private val nativeLibraryDir: File,
    private val extraBindMounts: List<WorkspaceBindMount> = emptyList(),
    private val sharedStorageBindMount: WorkspaceBindMount? = null,
    mountResolver: WorkspaceMountResolver? = null,
    private val patcher: RootfsPatcher = RootfsPatcher(),
) : WorkspaceShellRunner, ManagedWorkspaceProcessLauncher {
    private val patchLock = Any()
    private val mounts = mountResolver ?: WorkspaceMountResolver(extraBindMounts, sharedStorageBindMount)

    override fun execute(context: WorkspaceShellContext): WorkspaceCommandResult {
        unavailableReason(context)?.let { reason ->
            return WorkspaceCommandResult(
                exitCode = 127,
                stdout = "",
                stderr = reason,
            )
        }
        val pidFile = File(context.linuxDir, "${EXEC_DIR.trimStart('/')}/${UUID.randomUUID()}.pid")
        pidFile.parentFile?.mkdirs()
        val process = processBuilder(context, buildCommand(context, TRACKED_SCRIPT, "$EXEC_DIR/${pidFile.name}"))
            .redirectErrorStream(false)
            .start()
        return try {
            // 超时或取消时直接结束, 不留宽限期: 调用方已经不再等这条命令
            process.readResult(context.timeoutMillis, context.stdin) { terminateProot(this, pidFile) }
        } finally {
            pidFile.delete()
        }
    }

    override fun startBackground(context: WorkspaceShellContext, id: String): WorkspaceBackgroundCommand {
        unavailableReason(context)?.let { error(it) }
        // 日志放在 Rootfs 的 /tmp 下, 模型可以用 shell 直接 tail/grep; 应用启动时随 /tmp 一起清理
        val dir = File(context.linuxDir, BACKGROUND_DIR.trimStart('/')).apply { mkdirs() }
        val logFile = File(dir, "$id.log")
        val pidFile = File(dir, "$id.pid")
        val process = processBuilder(context, buildCommand(context, TRACKED_SCRIPT, "$BACKGROUND_DIR/$id.pid"))
            .redirectErrorStream(true)
            .redirectOutput(logFile)
            .redirectInput(File("/dev/null"))
            .start()
        return ProotBackgroundCommand(process, logFile, "$BACKGROUND_DIR/$id.log", pidFile)
    }

    private fun unavailableReason(context: WorkspaceShellContext): String? = when {
        !WorkspaceManager.isUsableRootfs(context.linuxDir) -> "Rootfs is not installed"
        !File(nativeLibraryDir, PROOT_EXEC).isFile ->
            "proot executable not found: ${File(nativeLibraryDir, PROOT_EXEC).absolutePath}"
        !File(nativeLibraryDir, PROOT_LOADER).isFile ->
            "proot loader not found: ${File(nativeLibraryDir, PROOT_LOADER).absolutePath}"
        else -> null
    }

    private fun processBuilder(context: WorkspaceShellContext, command: List<String>): ProcessBuilder {
        context.tempDir.mkdirs()
        synchronized(patchLock) { patcher.patch(context.linuxDir) }
        return ProcessBuilder(command)
            .directory(context.filesDir)
            .apply {
                if (context.shellCompatibilityMode) {
                    environment()["PROOT_NO_SECCOMP"] = "1"
                } else {
                    environment().remove("PROOT_NO_SECCOMP")
                }
                environment()["PROOT_LOADER"] = File(nativeLibraryDir, PROOT_LOADER).absolutePath
                environment()["PROOT_TMP_DIR"] = context.tempDir.absolutePath
                environment()["TMPDIR"] = context.tempDir.absolutePath
            }
    }

    override fun terminalLaunch(context: WorkspaceTerminalContext): WorkspaceTerminalLaunch {
        val shell = WorkspaceManager.rootfsShell(context.linuxDir)
        val args = prootArgs(context.linuxDir, context.filesDir, WORKSPACE_DIR, context.bindMounts)
        args += ROOTFS_ENV
        args += listOf(
            "USER=root",
            "SHELL=$shell",
            shell,
        )

        val env = mutableListOf(
            "PROOT_LOADER=${File(nativeLibraryDir, PROOT_LOADER).absolutePath}",
            "PROOT_TMP_DIR=${context.tempDir.absolutePath}",
            "TMPDIR=${context.tempDir.absolutePath}",
        )
        if (context.shellCompatibilityMode) {
            env += "PROOT_NO_SECCOMP=1"
        }

        return WorkspaceTerminalLaunch(
            executable = File(nativeLibraryDir, PROOT_EXEC).absolutePath,
            cwd = context.filesDir.absolutePath,
            args = args,
            env = env,
        )
    }

    override fun startManagedProcess(context: ManagedWorkspaceProcessContext): Process {
        require(context.command.isNotBlank()) { "Command is required" }
        require('\u0000' !in context.command) { "Command contains NUL" }
        require('\u0000' !in context.cwd) { "Working directory contains NUL" }
        require(context.linuxDir.hasUsableRootfs()) { "Rootfs is not installed" }

        val proot = File(nativeLibraryDir, PROOT_EXEC)
        val loader = File(nativeLibraryDir, PROOT_LOADER)
        require(proot.isFile) { "proot executable not found: ${proot.absolutePath}" }
        require(loader.isFile) { "proot loader not found: ${loader.absolutePath}" }

        context.tempDir.mkdirs()
        synchronized(patchLock) { patcher.patch(context.linuxDir) }
        return ProcessBuilder(
            buildCommand(
                proot = proot,
                filesDir = context.filesDir,
                linuxDir = context.linuxDir,
                cwd = managedProotCwd(context.cwd),
                commandText = context.command,
                allowSharedStorage = context.allowSharedStorage,
            ),
        )
            .directory(context.filesDir)
            .redirectErrorStream(false)
            .apply {
                environment()["PROOT_LOADER"] = loader.absolutePath
                environment()["PROOT_TMP_DIR"] = context.tempDir.absolutePath
                environment()["TMPDIR"] = context.tempDir.absolutePath
            }
            .start()
    }

    private fun buildCommand(
        context: WorkspaceShellContext,
        script: String,
        vararg extraArgs: String,
    ): List<String> = buildCommand(
        proot = File(nativeLibraryDir, PROOT_EXEC),
        filesDir = context.filesDir,
        linuxDir = context.linuxDir,
        cwd = context.prootCwd(),
        commandText = context.command,
        allowSharedStorage = context.allowSharedStorage,
        bindMounts = context.bindMounts,
        script = script,
        extraArgs = extraArgs.toList(),
    )

    internal fun buildCommand(
        proot: File,
        filesDir: File,
        linuxDir: File,
        cwd: String,
        commandText: String,
        allowSharedStorage: Boolean = false,
        bindMounts: List<WorkspaceBindMount> = emptyList(),
        script: String = EXEC_SCRIPT,
        extraArgs: List<String> = emptyList(),
    ): List<String> {
        // The resolver table already contains /workspace, which prootArgs adds itself.
        val allMounts = (mounts.bindMounts(filesDir, allowSharedStorage) + bindMounts)
            .filter { it.target.trimEnd('/') != WORKSPACE_DIR }
            .distinctBy { it.target.trimEnd('/') }
        val command = mutableListOf(proot.absolutePath)
        command += prootArgs(linuxDir, filesDir, cwd, allMounts)
        command += ROOTFS_ENV
        command += listOf(
            // Non-interactive conventions: no prompts, pagers or color escapes.
            "CI=true",
            "NO_COLOR=1",
            "PAGER=cat",
            WorkspaceManager.rootfsShell(linuxDir),
            "-l",
            "-c",
            script,
            "rikkahub",
            cwd,
            commandText,
        )
        command += extraArgs
        return command
    }

    /** PRoot 自身的参数: Rootfs、工作目录与挂载表, 命令执行和交互式终端共用 */
    private fun prootArgs(
        linuxDir: File,
        filesDir: File,
        cwd: String,
        bindMounts: List<WorkspaceBindMount>,
    ): MutableList<String> {
        val args = mutableListOf(
            "--root-id",
            "--link2symlink",
            "--kill-on-exit",
            "-r",
            linuxDir.absolutePath,
            "-w",
            cwd,
            "-b",
            "${filesDir.absolutePath}:$WORKSPACE_DIR",
        )

        bindMounts.forEach { mount ->
            if (mount.source.exists()) {
                args += "-b"
                args += "${mount.source.absolutePath}:${mount.target.trimEnd('/')}"
            }
        }

        WorkspaceManager.KERNEL_FS_MOUNTS.forEach { path ->
            if (File(path).exists()) {
                args += "-b"
                args += path
            }
        }
        return args
    }

    private fun WorkspaceShellContext.prootCwd(): String {
        val normalized = cwd.trim().trim('/')
        return if (normalized.isBlank()) {
            WORKSPACE_DIR
        } else {
            "$WORKSPACE_DIR/$normalized"
        }
    }

    internal fun managedProotCwd(cwd: String): String {
        val normalized = cwd.trim().replace('\\', '/')
        if (normalized.isBlank()) return WORKSPACE_DIR
        return if (normalized.startsWith('/')) {
            "/" + normalized.trim('/')
        } else {
            "$WORKSPACE_DIR/${normalized.trim('/')}"
        }
    }

    private fun File.hasUsableRootfs(): Boolean =
        isDirectory && File(this, "bin/sh").isFile

    private companion object {
        private const val PROOT_EXEC = "libproot_exec.so"
        private const val PROOT_LOADER = "libproot_loader.so"
        private val WORKSPACE_DIR = WorkspaceManager.ROOTFS_WORKSPACE_DIR

        // 命令通过位置参数传入, 避免任何转义; eval "$2" 对命令文本只求值一次, 等价于 bash -c "$cmd"
        private const val EXEC_SCRIPT = "cd -- \"\$1\" && eval \"\$2\""

        // 先把 shell 与 PRoot 的进程号写入 $3, 终止时据此给整组进程发信号, 见 terminateProot
        private const val TRACKED_SCRIPT = "echo \"\$\$ \$PPID\" > \"\$3\"; $EXEC_SCRIPT"

        /** Rootfs 内存放后台命令日志与进程号的目录 */
        private const val BACKGROUND_DIR = "/tmp/rikkahub/background"

        /** Rootfs 内存放前台命令进程号的目录 */
        private const val EXEC_DIR = "/tmp/rikkahub/exec"

        /** 清空宿主机环境变量后 Rootfs 内的基础环境 */
        private val ROOTFS_ENV = listOf(
            "/usr/bin/env",
            "-i",
            "HOME=${WorkspaceManager.ROOTFS_HOME_DIR}",
            "PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin",
            "TERM=xterm-256color",
            "LANG=C.UTF-8",
            "LC_ALL=C.UTF-8",
        )
    }
}
