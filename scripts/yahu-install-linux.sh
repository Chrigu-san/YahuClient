#!/usr/bin/env bash
# Installs Yahu Client on Arch Linux and Arch based distros (CachyOS, Ryoku, EndeavourOS, Manjaro, ...).
# It builds a real pacman package from packaging/arch/PKGBUILD, so pacman can update and remove it like anything else.
#
#   ./scripts/yahu-install-linux.sh              build the latest main from GitHub and install it
#   ./scripts/yahu-install-linux.sh --local      build this checkout instead (its committed state, current branch)
#   ./scripts/yahu-install-linux.sh --uninstall  remove Yahu Client again (your instances stay)
#
# Without a checkout:
#   curl -fsSL https://raw.githubusercontent.com/Chrigu-san/YahuClient/main/scripts/yahu-install-linux.sh | bash
#
# Microsoft login: put  YAHU_MSA_CLIENT_ID=<your id>  into ~/.config/yahuclient/build.env (same ID as in
# CMakeUserPresets.json on Windows), or set it later in the launcher under Settings > APIs.

set -euo pipefail

RAW_URL="https://raw.githubusercontent.com/Chrigu-san/YahuClient/main"
PKG="yahuclient-git"
WORK="${XDG_CACHE_HOME:-$HOME/.cache}/yahuclient-build"
ENV_FILE="${XDG_CONFIG_HOME:-$HOME/.config}/yahuclient/build.env"

say() { printf '\033[1;35m[yahu]\033[0m %s\n' "$*"; }
die() { printf '\033[1;31m[yahu]\033[0m %s\n' "$*" >&2; exit 1; }

mode="github"
case "${1:-}" in
  --local) mode="local" ;;
  --uninstall)
    say "Removing $PKG (instances in ~/.local/share/YahuClient stay)"
    sudo pacman -R "$PKG"
    exit 0 ;;
  -h|--help) sed -n '2,14p' "$0"; exit 0 ;;
  "") ;;
  *) die "Unknown option: $1 (try --help)" ;;
esac

[[ $EUID -eq 0 ]] && die "Don't run this as root. It asks for sudo itself when pacman needs it."
command -v pacman >/dev/null || die "No pacman found. This installer is for Arch based distros (Arch, CachyOS, Ryoku, ...)."

# which distro (only for the message, the steps are the same on all of them)
distro="Arch based"
if [[ -r /etc/os-release ]]; then
  # shellcheck disable=SC1091
  . /etc/os-release
  distro="${PRETTY_NAME:-${NAME:-$distro}}"
fi
say "System: $distro, kernel $(uname -r)"
if pacman -Sl cachyos >/dev/null 2>&1; then
  say "CachyOS repos found, pacman takes the optimized packages from there where it has them"
fi

say "Installing build tools (base-devel, git)"
sudo pacman -S --needed --noconfirm base-devel git

mkdir -p "$WORK"
script_dir="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" 2>/dev/null && pwd || true)"
repo_root=""
if [[ -n "$script_dir" && -f "$script_dir/../packaging/arch/PKGBUILD" ]]; then
  repo_root="$(cd "$script_dir/.." && pwd)"
  cp "$repo_root/packaging/arch/PKGBUILD" "$WORK/PKGBUILD"
else
  say "Fetching the PKGBUILD from GitHub"
  curl -fsSL "$RAW_URL/packaging/arch/PKGBUILD" -o "$WORK/PKGBUILD"
fi

if [[ "$mode" == "local" ]]; then
  [[ -n "$repo_root" ]] || die "--local only works from inside a YahuClient checkout"
  branch="$(git -C "$repo_root" rev-parse --abbrev-ref HEAD)"
  if [[ -n "$(git -C "$repo_root" status --porcelain)" ]]; then
    say "Note: uncommitted changes are NOT built, only the last commit of '$branch'"
  fi
  export YAHU_GIT_URL="git+file://$repo_root#branch=$branch"
  say "Building your checkout ($branch)"
  # makepkg keeps an old clone of the source around; drop it so the branch is fetched fresh
  rm -rf "$WORK/YahuClient"
else
  say "Building the latest main from GitHub"
fi

if [[ -f "$ENV_FILE" ]]; then
  say "Reading $ENV_FILE"
  set -a
  # shellcheck disable=SC1090
  . "$ENV_FILE"
  set +a
fi
if [[ -z "${YAHU_MSA_CLIENT_ID:-}" ]]; then
  say "No YAHU_MSA_CLIENT_ID set: Microsoft login needs it. Put it in $ENV_FILE or set it later in the launcher (Settings > APIs)."
fi

cd "$WORK"
say "Building (the first time takes a few minutes, Gradle and CMake need internet)"
makepkg -si --syncdeps --needed --cleanbuild

say "Done. Start it from your app menu (Yahu Client) or with: yahuclient"
