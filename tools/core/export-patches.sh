#!/usr/bin/env bash
# Writes the patches from an edited git copy of the staged tree (one commit
# "base", the edits uncommitted): export-patches.sh /path/to/tree
set -euo pipefail
out="$(cd "$(dirname "$0")" && pwd)/patches"
cd "$1"
one() { local f="$1"; shift; git diff --no-color --src-prefix=a/ --dst-prefix=b/ -- "$@" | sed "/^index /d" > "${out}/${f}"; }
one 0001-host-audio-and-pacing.patch core/sms/host.h core/sms/host.c
one 0002-mailbox-latency.patch core/sms/fujinet_cart.h core/sms/fujinet_cart.c core/sms/fujitcp_host.h core/sms/fujitcp_host.c
one 0003-session-additions.patch core/include/smssession.h core/src/session.c
one 0004-fujinet-runtime.patch core/src/fujinet_runtime.c
one 0005-vdp-next-event.patch core/sms/sms_internal.h core/sms/vdp.c
find "${out}" -size 0 -delete
