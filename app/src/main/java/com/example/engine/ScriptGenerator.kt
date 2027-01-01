package com.example.engine

import com.example.data.model.AppSettings

object ScriptGenerator {

    fun prepareRootfsScript(tarballPath: String, settings: AppSettings): String {
        val target = settings.chrootTargetPath
        return """
            #!/system/bin/sh
            set -eu
            ROOTFS="$target"
            TARBALL="$tarballPath"

            # Safety guard: refuse any path outside /data/local/
            case "${'$'}ROOTFS" in
              /data/local/*) ;;
              *) echo "ABORT: target path must stay under /data/local/"; exit 1 ;;
            esac

            mkdir -p "${'$'}ROOTFS"
            if [ -f "${'$'}TARBALL" ]; then
              echo "Extracting Debian ARM64 tarball to ${'$'}ROOTFS ..."
              tar --numeric-owner -xf "${'$'}TARBALL" -C "${'$'}ROOTFS"
              mkdir -p "${'$'}ROOTFS/dev" "${'$'}ROOTFS/dev/pts" "${'$'}ROOTFS/proc" "${'$'}ROOTFS/sys" "${'$'}ROOTFS/tmp" "${'$'}ROOTFS/run"
              chmod 1777 "${'$'}ROOTFS/tmp"
              echo "OK: Rootfs staged cleanly at ${'$'}ROOTFS"
            else
              echo "ERROR: Tarball not found at ${'$'}TARBALL"
              exit 2
            fi
        """.trimIndent()
    }

    fun mountChrootScript(settings: AppSettings): String {
        val target = settings.chrootTargetPath
        return """
            #!/system/bin/sh
            set -eu
            ROOTFS="$target"

            [ -d "${'$'}ROOTFS/bin" ] || [ -L "${'$'}ROOTFS/bin" ] || { echo "ERROR: Rootfs missing at ${'$'}ROOTFS"; exit 1; }

            mountpoint -q "${'$'}ROOTFS/dev"     || mount -o bind /dev "${'$'}ROOTFS/dev"
            mountpoint -q "${'$'}ROOTFS/dev/pts" || mount -t devpts devpts "${'$'}ROOTFS/dev/pts" -o gid=5,mode=620
            mountpoint -q "${'$'}ROOTFS/proc"    || mount -t proc proc "${'$'}ROOTFS/proc"
            mountpoint -q "${'$'}ROOTFS/sys"     || mount -t sysfs sysfs "${'$'}ROOTFS/sys"
            mountpoint -q "${'$'}ROOTFS/tmp"     || mount -t tmpfs tmpfs "${'$'}ROOTFS/tmp" -o mode=1777,size=512M

            # Copy Android DNS resolver only into the Debian chroot
            if [ -f /system/etc/resolv.conf ]; then
              cp /system/etc/resolv.conf "${'$'}ROOTFS/etc/resolv.conf"
            else
              printf 'nameserver 1.1.1.1\nnameserver 8.8.8.8\n' > "${'$'}ROOTFS/etc/resolv.conf"
            fi
            echo "OK: Chroot bind-mounts ready (running shared Android kernel: $(uname -r))"
        """.trimIndent()
    }

    fun configureAptAndXfceScript(settings: AppSettings): String {
        val target = settings.chrootTargetPath
        val release = settings.debianRelease
        val mirror = settings.debianMirrorUrl.trimEnd('/')
        val user = settings.linuxUsername
        val extras = if (settings.installXfceExtras) " xfce4-goodies" else ""
        val dpi = settings.displayDpi
        return """
            #!/system/bin/sh
            set -eu
            ROOTFS="$target"

            cat > "${'$'}ROOTFS/etc/apt/sources.list" <<EOF
            deb $mirror $release main contrib non-free-firmware
            deb $mirror $release-updates main contrib non-free-firmware
            deb https://security.debian.org/debian-security $release-security main contrib non-free-firmware
            EOF

            chroot "${'$'}ROOTFS" /usr/bin/env -i \
              HOME=/root PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin \
              DEBIAN_FRONTEND=noninteractive \
              /bin/sh -c '
                apt-get update &&
                apt-get install -y --no-install-recommends \
                  sudo dbus-x11 xfce4 xfce4-terminal thunar xfce4-settings lightdm lightdm-gtk-greeter$extras &&
                (id -u $user >/dev/null 2>&1 || adduser --disabled-password --gecos "" $user) &&
                usermod -aG sudo $user &&
                mkdir -p /home/$user/.config/xfce4 &&
                printf "Xft.dpi: $dpi\n" > /home/$user/.Xresources &&
                chown -R $user:$user /home/$user
              '
        """.trimIndent()
    }

    fun startXfceSessionScript(settings: AppSettings): String {
        val target = settings.chrootTargetPath
        val user = settings.linuxUsername
        val dpi = settings.displayDpi
        return """
            #!/system/bin/sh
            set -eu
            ROOTFS="$target"

            # Verify kernel display handoff exists — NO VNC fallback is used
            if [ ! -e /dev/dri/card0 ] && [ ! -e /dev/graphics/fb0 ] && [ ! -S /tmp/.X11-unix/X0 ]; then
              echo "ERROR: No direct DRM/KMS, framebuffer, or native X11 socket available."
              echo "Android SurfaceFlinger owns the display. NativeLinux does not launch VNC."
              exit 3
            fi

            chroot "${'$'}ROOTFS" /usr/bin/env -i \
              HOME=/home/$user USER=$user \
              PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin \
              DISPLAY=:0 \
              GDK_SCALE=1 \
              QT_AUTO_SCREEN_SCALE_FACTOR=1 \
              /bin/su - $user -c "xrdb -merge ~/.Xresources 2>/dev/null || true; startxfce4 --with-ck-launch"
        """.trimIndent()
    }

    fun unmountRecoveryScript(settings: AppSettings): String {
        val target = settings.chrootTargetPath
        return """
            #!/system/bin/sh
            ROOTFS="$target"
            case "${'$'}ROOTFS" in
              /data/local/*) ;;
              *) echo "ABORT: invalid chroot path"; exit 1 ;;
            esac

            echo "Checking processes inside ${'$'}ROOTFS ..."
            fuser -km "${'$'}ROOTFS" 2>/dev/null || true

            for MP in dev/pts dev proc sys tmp run; do
              if mountpoint -q "${'$'}ROOTFS/${'$'}MP" 2>/dev/null; then
                umount "${'$'}ROOTFS/${'$'}MP" 2>/dev/null || umount -l "${'$'}ROOTFS/${'$'}MP" 2>/dev/null || true
                echo "Unmounted ${'$'}ROOTFS/${'$'}MP"
              fi
            done
            echo "OK: Recovery unmount sweep finished. Android partitions untouched."
        """.trimIndent()
    }

    fun removeInstallationScript(settings: AppSettings): String {
        val target = settings.chrootTargetPath
        return """
            #!/system/bin/sh
            set -eu
            ROOTFS="$target"
            case "${'$'}ROOTFS" in
              /data/local/nativelinux/*) ;;
              *) echo "ABORT: automated removal only allowed under /data/local/nativelinux/"; exit 1 ;;
            esac

            # Ensure unmounted before removing files
            for MP in dev/pts dev proc sys tmp run; do
              if mountpoint -q "${'$'}ROOTFS/${'$'}MP" 2>/dev/null; then
                echo "ABORT: ${'$'}ROOTFS/${'$'}MP is still mounted. Run Safe Unmount first."
                exit 2
              fi
            done
            rm -rf "${'$'}ROOTFS"
            echo "OK: Removed ${'$'}ROOTFS safely."
        """.trimIndent()
    }

    fun bootLinuxNamespaceScript(settings: AppSettings, ns: com.example.data.model.NamespaceConfig): String {
        val target = settings.chrootTargetPath
        val safeHost = ns.hostname.trim().replace(Regex("[^a-zA-Z0-9-]"), "").ifBlank { "nativelinux" }.take(32)
        val unshareFlags = buildList {
            if (ns.useMountNs) add("-m")
            if (ns.useUtsNs) add("-u")
            if (ns.useIpcNs) add("-i")
            if (ns.usePidNs) add("-p")
            if (ns.useNetNs) add("-n")
            if (ns.useCgroupNs) add("-C")
            if (ns.useUserNs) add("-U")
            if (ns.usePidNs) add("-f")
        }.joinToString(" ")

        val extraBinds = buildString {
            if (ns.bindDrmGpu) {
                appendLine("""  [ -d /dev/dri ] && mkdir -p "${'$'}ROOTFS/dev/dri" && (mountpoint -q "${'$'}ROOTFS/dev/dri" || mount -o bind /dev/dri "${'$'}ROOTFS/dev/dri") || true""")
                appendLine("""  [ -e /dev/kgsl-3d0 ] && touch "${'$'}ROOTFS/dev/kgsl-3d0" && (mountpoint -q "${'$'}ROOTFS/dev/kgsl-3d0" || mount -o bind /dev/kgsl-3d0 "${'$'}ROOTFS/dev/kgsl-3d0") || true""")
                appendLine("""  [ -e /dev/mali0 ] && touch "${'$'}ROOTFS/dev/mali0" && (mountpoint -q "${'$'}ROOTFS/dev/mali0" || mount -o bind /dev/mali0 "${'$'}ROOTFS/dev/mali0") || true""")
            }
            if (ns.bindFramebuffer) {
                appendLine("""  [ -d /dev/graphics ] && mkdir -p "${'$'}ROOTFS/dev/graphics" && (mountpoint -q "${'$'}ROOTFS/dev/graphics" || mount -o bind /dev/graphics "${'$'}ROOTFS/dev/graphics") || true""")
            }
            if (ns.bindAudioSnd) {
                appendLine("""  [ -d /dev/snd ] && mkdir -p "${'$'}ROOTFS/dev/snd" && (mountpoint -q "${'$'}ROOTFS/dev/snd" || mount -o bind /dev/snd "${'$'}ROOTFS/dev/snd") || true""")
            }
            if (ns.bindInputEvents) {
                appendLine("""  [ -d /dev/input ] && mkdir -p "${'$'}ROOTFS/dev/input" && (mountpoint -q "${'$'}ROOTFS/dev/input" || mount -o bind /dev/input "${'$'}ROOTFS/dev/input") || true""")
            }
            if (ns.bindDevShm) {
                appendLine("""  mkdir -p "${'$'}ROOTFS/dev/shm" && (mountpoint -q "${'$'}ROOTFS/dev/shm" || mount -t tmpfs -o mode=1777,size=256M tmpfs "${'$'}ROOTFS/dev/shm") || true""")
            }
        }

        val dbusSnippet = if (ns.startDbus) {
            """if [ -x /usr/bin/dbus-daemon ]; then mkdir -p /run/dbus; /usr/bin/dbus-daemon --system --fork 2>/dev/null || true; fi"""
        } else "true"

        val xfceSnippet = if (ns.autoAttemptXfce) {
            """
            if [ -e /dev/dri/card0 ] || [ -e /dev/graphics/fb0 ] || [ -S /tmp/.X11-unix/X0 ]; then
              echo "DISPLAY_NODE_PRESENT: Attempting native XFCE start..."
            else
              echo "HEADLESS_NS: No direct DRM/FB/X11 handoff available (SurfaceFlinger owns display). No VNC started."
            fi
            """.trimIndent()
        } else {
            """echo "XFCE auto-attempt disabled — running headless namespace session." """
        }

        return """
            #!/system/bin/sh
            set -eu
            ROOTFS="$target"
            PIDFILE="/data/local/nativelinux/boot.pid"
            mkdir -p /data/local/nativelinux

            case "${'$'}ROOTFS" in
              /data/local/*) ;;
              *) echo "ABORT: target path must stay under /data/local/"; exit 1 ;;
            esac

            [ -d "${'$'}ROOTFS/bin" ] || [ -L "${'$'}ROOTFS/bin" ] || { echo "ERROR: Debian rootfs missing at ${'$'}ROOTFS. Stage archive first."; exit 2; }

            echo "STAGE: Preparing mount namespace & virtual filesystems..."
            mountpoint -q "${'$'}ROOTFS/dev"     || mount -o bind /dev "${'$'}ROOTFS/dev"
            mountpoint -q "${'$'}ROOTFS/dev/pts" || mount -t devpts devpts "${'$'}ROOTFS/dev/pts" -o gid=5,mode=620
            mountpoint -q "${'$'}ROOTFS/proc"    || mount -t proc proc "${'$'}ROOTFS/proc"
            mountpoint -q "${'$'}ROOTFS/sys"     || mount -t sysfs sysfs "${'$'}ROOTFS/sys"
            mountpoint -q "${'$'}ROOTFS/tmp"     || mount -t tmpfs tmpfs "${'$'}ROOTFS/tmp" -o mode=1777,size=512M
            mountpoint -q "${'$'}ROOTFS/run"     || mount -t tmpfs tmpfs "${'$'}ROOTFS/run" -o mode=0755,size=128M
            $extraBinds

            # Copy DNS only into chroot
            if [ -f /system/etc/resolv.conf ]; then
              cp /system/etc/resolv.conf "${'$'}ROOTFS/etc/resolv.conf"
            else
              printf 'nameserver 1.1.1.1\nnameserver 8.8.8.8\n' > "${'$'}ROOTFS/etc/resolv.conf"
            fi

            echo "STAGE: Launching isolated Linux namespace (flags: ${unshareFlags.ifBlank { "chroot-only" }})..."
            UNSHARE_BIN="$(command -v unshare 2>/dev/null || true)"
            if [ -n "${'$'}UNSHARE_BIN" ] && [ -n "$unshareFlags" ]; then
              nohup "${'$'}UNSHARE_BIN" $unshareFlags sh -c '
                mount --make-rprivate / 2>/dev/null || true
                hostname $safeHost 2>/dev/null || true
                chroot "$target" /usr/bin/env -i \
                  HOME=/root USER=root HOSTNAME=$safeHost TERM=xterm-256color \
                  PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin \
                  /bin/sh -c "$dbusSnippet; echo BOOTED_NS_PID=${'$'}${'$'}; exec sleep infinity"
              ' >/data/local/nativelinux/boot.log 2>&1 &
              NS_PID=${'$'}!
              echo "${'$'}NS_PID" > "${'$'}PIDFILE"
              sleep 1
              if kill -0 "${'$'}NS_PID" 2>/dev/null; then
                echo "BOOTED_PID=${'$'}NS_PID"
                echo "BOOT_METHOD=unshare ($unshareFlags) + chroot"
              else
                echo "WARN: unshare exited immediately — check /data/local/nativelinux/boot.log"
                cat /data/local/nativelinux/boot.log 2>/dev/null || true
                exit 3
              fi
            else
              echo "WARN: unshare binary or flags unavailable; falling back to plain chroot verification."
              chroot "${'$'}ROOTFS" /bin/sh -c 'echo BOOT_METHOD=chroot-only; uname -r'
            fi

            $xfceSnippet
            echo "KERNEL_NOTE=Shared Android kernel: $(uname -r)"
        """.trimIndent()
    }

    fun stopLinuxNamespaceScript(settings: AppSettings): String {
        val target = settings.chrootTargetPath
        return """
            #!/system/bin/sh
            ROOTFS="$target"
            PIDFILE="/data/local/nativelinux/boot.pid"

            if [ -f "${'$'}PIDFILE" ]; then
              PID="$(cat "${'$'}PIDFILE" 2>/dev/null || true)"
              if [ -n "${'$'}PID" ] && kill -0 "${'$'}PID" 2>/dev/null; then
                kill -TERM "${'$'}PID" 2>/dev/null || true
                sleep 1
                kill -KILL "${'$'}PID" 2>/dev/null || true
                echo "Stopped namespace PID ${'$'}PID"
              fi
              rm -f "${'$'}PIDFILE"
            fi

            fuser -km "${'$'}ROOTFS" 2>/dev/null || true
            for MP in dev/shm dev/dri dev/graphics dev/snd dev/input dev/pts dev proc sys tmp run; do
              if mountpoint -q "${'$'}ROOTFS/${'$'}MP" 2>/dev/null; then
                umount "${'$'}ROOTFS/${'$'}MP" 2>/dev/null || umount -l "${'$'}ROOTFS/${'$'}MP" 2>/dev/null || true
                echo "Unmounted ${'$'}ROOTFS/${'$'}MP"
              fi
            done
            echo "OK: Namespace shutdown & unmount complete. Android intact."
        """.trimIndent()
    }

    fun installDriversScript(settings: AppSettings, packages: List<String>): String {
        val target = settings.chrootTargetPath
        val safePackages = packages.map { it.replace(Regex("[^a-zA-Z0-9.+_-]"), "") }
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" ")
        return """
            #!/system/bin/sh
            set -eu
            ROOTFS="$target"
            [ -d "${'$'}ROOTFS/bin" ] || [ -L "${'$'}ROOTFS/bin" ] || { echo "ERROR: Rootfs missing at ${'$'}ROOTFS"; exit 2; }
            chroot "${'$'}ROOTFS" /usr/bin/env -i \
              HOME=/root PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin \
              DEBIAN_FRONTEND=noninteractive \
              /bin/sh -c "apt-get update && apt-get install -y --no-install-recommends $safePackages"
            echo "OK: Installed driver packages: $safePackages"
        """.trimIndent()
    }
}
