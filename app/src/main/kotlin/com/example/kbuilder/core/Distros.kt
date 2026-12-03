package com.example.kbuilder.core

data class Distro(
    val id: String,
    val displayName: String,
    val archiveName: String,
    val sizeMb: Int,
    val libc: String,
    val archiveUrl: String,
    val checksumUrl: String,
    val note: String,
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

    val all: List<Distro> = listOf(alpine, ubuntu)

    val default: Distro = alpine

    fun find(id: String?): Distro = all.firstOrNull { it.id == id } ?: default
}
