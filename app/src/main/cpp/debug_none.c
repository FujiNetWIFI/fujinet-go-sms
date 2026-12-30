/*
 * debug_none -- the debugger's side of the session, in an app without one.
 *
 * Copyright (C) 2026 Thomas Cherryhomes
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
#include <stddef.h>

#include "session_internal.h"
#include "smsdebug.h"

smsdebug *smsdebug_get(smssession *s) { (void)s; return NULL; }
void smsdebug_attach(smsdebug *d) { (void)d; }
void smsdebug_stop(smsdebug *d) { (void)d; }
void smsdebug_trace_fujinet(struct smssession *s) { (void)s; }
void smsdebug_before_power_cycle(struct smssession *s) { (void)s; }
void smsdebug_after_power_cycle(struct smssession *s) { (void)s; }
void smsdebug_destroy(struct smssession *s) { (void)s; }
