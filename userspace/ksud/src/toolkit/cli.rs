use super::{bench, status};
use anyhow::Result;
use clap::Subcommand;
use serde::Serialize;

#[derive(Subcommand, Debug)]
pub enum ToolkitCommands {
    /// Show toolkit status as JSON
    Status,
    /// Measure sucompat system call overhead and print JSON
    Bench {
        /// Cap the CPU at its lowest frequency for steadier numbers
        #[arg(long)]
        stable: bool,
        /// CPU to run on (default: highest allowed CPU)
        #[arg(long)]
        cpu: Option<u32>,
    },
    #[command(hide = true)]
    BenchWorker {
        #[arg(long)]
        cpu: u32,
    },
    /// Override the LKM / late load / PR build flags reported to the manager
    Flags {
        #[command(subcommand)]
        command: FlagsCommands,
    },
}

#[derive(Subcommand, Debug)]
pub enum FlagsCommands {
    /// Report the given flag bits until reboot (other editable bits are cleared)
    Set { flags: u32 },
    /// Report the real flags again
    Reset,
}

fn print_json<T: Serialize>(value: &T) -> Result<()> {
    println!("{}", serde_json::to_string(value)?);
    Ok(())
}

pub fn run_toolkit(cmd: ToolkitCommands) -> Result<()> {
    match cmd {
        ToolkitCommands::Status => print_json(&status::status()),
        ToolkitCommands::Bench { stable, cpu } => print_json(&bench::run(stable, cpu)?),
        ToolkitCommands::BenchWorker { cpu } => print_json(&bench::run_worker(cpu)?),
        ToolkitCommands::Flags { command } => match command {
            FlagsCommands::Set { flags } => status::set_flags(flags),
            FlagsCommands::Reset => status::reset_flags(),
        },
    }
}
