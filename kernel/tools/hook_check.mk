# SPDX-License-Identifier: GPL-2.0
#
# Compile-time check that the manual hooks this branch needs were
# actually integrated into the target kernel source. Adapted from
# BakaSU's kernel/tools/manual_hook_check.mk and
# kernel/tools/inline_hook_check.mk (Baka-SU/BakaSU, GPL-2.0),
# reduced to this branch's entry points:
#
#   - execveat/faccessat/stat/vfs_fstat/sys_read/sys_reboot hooks are
#     always required (inserted by the SuSFS patch and/or the inline
#     hook script in a non-GKI tree).
#   - ksu_handle_setresuid in kernel/sys.c is required only with
#     CONFIG_KSU_SUSFS=y; without SuSFS the LSM hook covers setuid.
#   - Input needs no source hook: this branch registers an
#     input_handler internally.
#   - BakaSU's "incompatible hook" rejections are deliberately not
#     ported: this branch and the 4.19 SuSFS patch still use the
#     ksu_*_hook static-key names those checks reject.
#
# A missing hook is a build error here instead of a silent no-root
# or a bootloop on device. Builders that patch hooks in after this
# Makefile is parsed can opt out with KSU_SKIP_HOOK_CHECK=1.

ifeq ($(KSU_SKIP_HOOK_CHECK),1)
$(info -- $(REPO_NAME)/hook_check: skipped (KSU_SKIP_HOOK_CHECK=1))
else

define ksu_check_hook
  ifeq ($$(shell grep -q -w "$(1)" $(2) 2>/dev/null; echo $$$$?),0)
      $$(info -- $$(REPO_NAME)/hook_check: $(1) found in $(3))
  else
      $$(info -- $$(REPO_NAME)/hook_check: You lost the $(1) hook in $(3))
      $$(error Integrate the $(1) hook into $(3), or build with KSU_SKIP_HOOK_CHECK=1 if you patch hooks in later)
  endif
endef

$(eval $(call ksu_check_hook,ksu_handle_execveat,$(srctree)/fs/exec.c,fs/exec.c))
$(eval $(call ksu_check_hook,ksu_handle_faccessat,$(srctree)/fs/open.c,fs/open.c))
$(eval $(call ksu_check_hook,ksu_handle_stat,$(srctree)/fs/stat.c,fs/stat.c))
$(eval $(call ksu_check_hook,ksu_handle_vfs_fstat,$(srctree)/fs/stat.c,fs/stat.c))
$(eval $(call ksu_check_hook,ksu_handle_sys_read,$(srctree)/fs/read_write.c,fs/read_write.c))
$(eval $(call ksu_check_hook,ksu_handle_sys_reboot,$(srctree)/kernel/reboot.c,kernel/reboot.c))

ifeq ($(CONFIG_KSU_SUSFS),y)
$(eval $(call ksu_check_hook,ksu_handle_setresuid,$(srctree)/kernel/sys.c,kernel/sys.c))
else
$(info -- $(REPO_NAME)/hook_check: no SuSFS, setuid covered by the LSM hook)
endif

endif
