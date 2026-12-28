#!/usr/bin/env bash
set -euo pipefail

PACKAGE_NAME="com.aistudio.supersnake.vkrpmz"
ANDROID_ID="${1:-}"

if [ -z "$ANDROID_ID" ]; then
  if command -v adb >/dev/null 2>&1; then
    echo "Reading ANDROID_ID from connected device via adb..."
    ANDROID_ID="$(adb shell settings get secure android_id | tr -d '\r\n')"
  fi
fi

if [ -z "$ANDROID_ID" ] || [ "$ANDROID_ID" = "null" ]; then
  echo "Usage: ./scripts/bind_admin_device.sh <ANDROID_ID>"
  echo "Tip: Connect phone with USB debugging enabled and run without args, or copy the hash directly from the app's Admin panel."
  exit 1
fi

INPUT="${PACKAGE_NAME}:${ANDROID_ID}"
if command -v sha256sum >/dev/null 2>&1; then
  HASH="$(printf '%s' "$INPUT" | sha256sum | awk '{print $1}')"
elif command -v shasum >/dev/null 2>&1; then
  HASH="$(printf '%s' "$INPUT" | shasum -a 256 | awk '{print $1}')"
else
  echo "Error: sha256sum or shasum is required."
  exit 1
fi

SHORT="$(echo "$HASH" | awk '{print toupper(substr($0,1,4) "…" substr($0,length($0)-3,4))}')"

cat <<EOF

=== SuperSnake Admin Device Hash ===
Package:        $PACKAGE_NAME
Device Hash:    $HASH
Short Label:    $SHORT

To authorize this device with your verified Google admin account in Firebase:
1. Open the app (DEBUG build), sign in with your Google admin account, and tap "Привязать устройство" in Multiplayer.
2. (Optional) To add another admin UID in Firebase Console -> Firestore -> collection "admins" -> document "<FIREBASE_UID>":
{
  "enabled": true,
  "boundDeviceHash": "$HASH"
}

Note: Firestore security rules enforce admin privileges via your verified Google account email or /admins/{uid}, never by device ID alone.
EOF
