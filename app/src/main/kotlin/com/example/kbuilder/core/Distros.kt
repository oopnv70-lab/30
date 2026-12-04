package com.example.kbuilder.core

data class Distro(
    val id: String,
    val displayName: String,
    val archiveName: String,
    val sizeMb: Int,
    val libc: String,
    val archiveUrl: String,
    val note: String,
    val checksumUrl: String? = null,
    val checksumSha: String? = null,
)

object Distros {

    val alpine = Distro(
        id = "alpine",
        displayName = "Alpine Linux",
        archiveName = "alpine-minirootfs-3.24.0-aarch64.tar.gz",
        sizeMb = 4,
        libc = "musl",
        archiveUrl = "https://dl-cdn.alpinelinux.org/alpine/v3.24/releases/aarch64/alpine-minirootfs-3.24.0-aarch64.tar.gz",
        checksumUrl = "https://dl-cdn.alpinelinux.org/alpine/v3.24/releases/aarch64/alpine-minirootfs-3.24.0-aarch64.tar.gz.sha256",
        note = "体积最小，打包与基础工具够用",
    )

    val ubuntu = Distro(
        id = "ubuntu",
        displayName = "Ubuntu Base",
        archiveName = "ubuntu-base-24.04.5-base-arm64.tar.gz",
        sizeMb = 29,
        libc = "glibc",
        archiveUrl = "https://cdimage.ubuntu.com/ubuntu-base/releases/24.04/release/ubuntu-base-24.04.5-base-arm64.tar.gz",
        checksumUrl = "https://cdimage.ubuntu.com/ubuntu-base/releases/24.04/release/SHA256SUMS",
        note = "glibc 环境，兼容厂商脚本与预编译工具",
    )

    val debian = Distro(
        id = "debian",
        displayName = "Debian 12",
        archiveName = "debian-12-genericcloud-arm64.tar.xz",
        sizeMb = 197,
        libc = "glibc",
        archiveUrl = "https://cloud.debian.org/images/cloud/bookworm/latest/debian-12-genericcloud-arm64.tar.xz",
        checksumUrl = "https://cloud.debian.org/images/cloud/bookworm/latest/SHA512SUMS",
        note = "完整发行版，含 systemd 与完整软件源，下载约 200 MB",
    )

    val all: List<Distro> = listOf(alpine, ubuntu, debian)

    val default: Distro = alpine

    fun find(id: String?): Distro = all.firstOrNull { it.id == id } ?: default
}
