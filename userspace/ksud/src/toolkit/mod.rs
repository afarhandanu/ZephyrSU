//! KSU Toolkit helpers for the manager's KSU Toolkit page.
//!
//! Only the parts ZephyrSU did not already have: the sucompat benchmark, the
//! Zygisk umount-provider hint and the GET_INFO flag overrides. Manager
//! switching, version/uname overrides, umount paths and sulog keep using
//! their existing ZephyrSU commands.
mod bench;
pub mod cli;
mod status;

pub use bench::pending_features;
