#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p run/sq/mods
cd run/sq/mods
fetch() {
    local url=$1 hash=$2 file=${1##*/}
    if ! echo "$hash  $file" | sha256sum -c --status; then
        curl --fail --location --retry 3 "$url" -o "$file.part"
        echo "$hash  $file.part" | sha256sum -c
        mv "$file.part" "$file"
    fi
}
fetch https://mediafilez.forgecdn.net/files/9845/443/nuclearsq-0.99.6.2-all.jar 90822c3f47a1e052c81685dd324c2d3274c895c7d51cca12760ae43a5ac14779
fetch https://cdn.modrinth.com/data/8BmcQJ2H/versions/Grwn5rUB/geckolib-neoforge-1.21.1-4.9.3.jar 20a1995e4074f387ff549e2c57ea79dd7d41ee83c6afb9dd6a6e840e592d1c47
