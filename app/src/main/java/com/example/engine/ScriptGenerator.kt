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
}
