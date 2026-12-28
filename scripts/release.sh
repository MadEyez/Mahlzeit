#!/usr/bin/env bash
# Build exactly HEAD twice. Signing and publication are explicit opt-ins.
set -euo pipefail
cd "$(dirname "$0")/.."
mode=${1:-}
if ! [[ $# == 0 || ( $# == 1 && ( $mode == --sign || $mode == --publish ) ) ]]; then
    echo "Usage: $0 [--sign|--publish]" >&2
    exit 2
fi
fail() { echo "$*" >&2; exit 1; }
commit=$(git rev-parse HEAD)
[[ -z $(git status --porcelain) ]] || { echo "Commit or stash changes first." >&2; exit 1; }
tools="${ANDROID_HOME:?Set ANDROID_HOME}/build-tools/35.0.0"
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
git show "$commit:build.gradle.kts" > "$work/gradle"
version=$(sed -n 's/^ *versionName = "\(.*\)"$/\1/p' "$work/gradle")
code=$(sed -n 's/^ *versionCode = \([0-9]*\)$/\1/p' "$work/gradle")
[[ $version =~ ^[0-9]+\.[0-9]+\.[0-9]+$ && $code =~ ^[0-9]+$ ]]
repo=MadEyez/mensaplan-android
remote="https://github.com/$repo.git"
tag="v$version"
check_ci() {
    local result
    result=$(gh api "repos/$repo/actions/workflows/ci.yml/runs?branch=main&event=push&head_sha=$commit&per_page=1" \
        --jq '.workflow_runs[0] | .conclusion // .status // "missing"') ||
        fail "Cannot read Android CI. Check GitHub Actions access."
    [[ $result == success ]] ||
        fail "Android CI for $commit: $result. See https://github.com/$repo/actions/workflows/ci.yml"
}

check_target() {
    local refs
    refs=$(git ls-remote --refs "$remote" refs/heads/main "refs/tags/$tag")
    [[ $refs != *"refs/tags/$tag"* ]] || fail "$tag already exists on GitHub."
    [[ $refs == "$commit"$'\trefs/heads/main' ]] || fail "HEAD must match GitHub main."
    ! git show-ref --verify --quiet "refs/tags/$tag" || fail "$tag already exists locally."
    check_ci
}

if [[ $mode == --publish ]]; then
    notes="releases/$version.md"
    git show "$commit:$notes" > "$work/changes" || fail "Missing release notes: $notes"
    grep -q '[^[:space:]]' "$work/changes" || fail "Empty release notes: $notes"
    export GH_HOST=github.com
    command -v gh >/dev/null || fail "Install GitHub CLI first."
    command -v curl >/dev/null || fail "Install curl first."
    gh auth status --hostname github.com >/dev/null
    check_target
    previous=$(gh api "repos/$repo/releases/latest" --jq .tag_name)
    [[ $previous =~ ^v[0-9]+\.[0-9]+\.[0-9]+$ ]] || fail "Unexpected latest tag: $previous"
    [[ $previous != "$tag" && $(printf '%s\n' "$previous" "$tag" | sort -V | tail -1) == "$tag" ]] ||
        fail "$tag must be newer than $previous."
    git fetch --no-tags "$remote" "refs/tags/$previous:refs/tags/$previous"
    oldCode=$(git show "refs/tags/$previous:build.gradle.kts" | sed -n 's/^ *versionCode = \([0-9]*\)$/\1/p')
    [[ $oldCode =~ ^[0-9]+$ && $code -gt $oldCode ]] || fail "Increase versionCode from $previous."
    for locale in de-DE en-US; do
        git show "$commit:fastlane/metadata/android/$locale/changelogs/$code.txt" > "$work/$locale"
        grep -q '[^[:space:]]' "$work/$locale" || fail "Empty changelog: $locale"
    done
fi
apk=build/outputs/apk/release/Mensaplan-release-unsigned.apk
for run in first second; do
    mkdir "$work/$run"
    git archive "$commit" | tar -x -C "$work/$run"
    (
        cd "$work/$run"
        ./gradlew --no-build-cache --no-configuration-cache assembleRelease
        if [[ $run == first ]]; then
            ./gradlew --no-build-cache --no-configuration-cache check lintRelease checkFdroidMetadata
        fi
    )
done
sourceApk="$work/first/$apk"
cmp "$sourceApk" "$work/second/$apk"
"$tools/zipalign" -c -P 16 4 "$sourceApk"
check_package() {
    "$tools/aapt" dump badging "$1" | grep -F "package: name='org.mensaplan.app' versionCode='$code' versionName='$version'"
}
check_package "$sourceApk"
echo "Verified commit $commit"
sha256sum "$sourceApk"
[[ $# == 1 ]] || exit 0
name="Mensaplan-$version.apk"
mkdir -p build/distributions
out="build/distributions/$name"
[[ ! -e $out || $mode == --publish ]] || { echo "$out already exists" >&2; exit 1; }
signed="$work/$name"
"$tools/apksigner" sign --ks "${KEYSTORE:?Set KEYSTORE}" --ks-key-alias mensaplan \
    --alignment-preserved true --v4-signing-enabled false --out "$signed" "$sourceApk"
certificate=ef465b73ed9beac8cd5ff4b3d40a4902b60a8f44e147e3f161d5d851ebbbc415
"$tools/apksigner" verify --verbose --print-certs "$signed" | tee /dev/stderr |
    grep -Fx "Signer #1 certificate SHA-256 digest: $certificate"
"$tools/zipalign" -c -P 16 4 "$signed"
check_package "$signed"
[[ $(git rev-parse HEAD) == "$commit" ]]
cp --no-clobber "$signed" "$out"
cmp "$signed" "$out"
(cd build/distributions && sha256sum "$name" | tee "$name.sha256")

[[ $mode == --publish ]] || exit 0
minSdk=$("$tools/aapt" dump badging "$signed" | sed -n "s/^sdkVersion:'\([0-9]*\)'$/\1/p")
[[ $minSdk =~ ^[0-9]+$ ]] || fail "Missing minimum SDK."
digest=$(sha256sum "$signed")
{
    printf '## Neu in Mahlzeit %s\n\n' "$version"
    printf '%s\n\n' "$(cat "$work/changes")"
    printf '## Installation\n\n'
    if [[ $minSdk == 26 ]]; then
        printf 'Android 8.0 oder neuer (API 26)'
    else
        printf 'Android API %s oder neuer' "$minSdk"
    fi
    printf ' · Versionscode %s · Paket `org.mensaplan.app`\n\n' "$code"
    printf -- '- APK `%s` (SHA-256) – `%s`\n' "$name" "${digest%% *}"
    printf -- '- Signaturzertifikat (SHA-256) – `%s`\n' "$certificate"
} > "$work/notes"

check_target
gh release create "$tag" "$signed" --repo "$repo" --target "$commit" --latest \
    --title "Mahlzeit $version" --notes-file "$work/notes"
echo "Published $tag. Verifying public tag and APK..."
git fetch --no-tags "$remote" "refs/tags/$tag:refs/tags/$tag"
[[ $(git rev-parse "refs/tags/$tag^{commit}") == "$commit" ]] || fail "Published tag mismatch."
curl -fsSL --retry 3 "https://github.com/$repo/releases/download/$tag/$name" -o "$work/download"
cmp "$signed" "$work/download"
echo "Verified $tag and $name on GitHub."
