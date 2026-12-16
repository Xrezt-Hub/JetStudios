//! Sandboxed Luau runner for editor scripts. There is no Roblox API here:
//! only the Luau language plus `print` and `warn`.

use mlua::{Lua, Value, Variadic, VmState};
use std::sync::{Arc, Mutex};
use std::time::{Duration, Instant};

const TIME_LIMIT: Duration = Duration::from_secs(2);
const MEMORY_LIMIT: usize = 32 * 1024 * 1024;
const MAX_LINES: usize = 200;

/// Runs `source` and returns the output lines, each prefixed with its level.
pub fn run(source: &str) -> Vec<String> {
    let out = Arc::new(Mutex::new(Vec::new()));
    if let Err(e) = execute(source, &out) {
        let message = e.to_string().replace('\n', " ");
        out.lock()
            .unwrap_or_else(|p| p.into_inner())
            .push(format!("[Error] {message}"));
    }
    let lines = out.lock().unwrap_or_else(|p| p.into_inner());
    lines.clone()
}

fn execute(source: &str, out: &Arc<Mutex<Vec<String>>>) -> mlua::Result<()> {
    let lua = Lua::new();
    lua.set_memory_limit(MEMORY_LIMIT)?;
    for (name, prefix) in [("print", "[Luau]"), ("warn", "[Warn]")] {
        let sink = Arc::clone(out);
        let function = lua.create_function(move |_, args: Variadic<Value>| {
            let mut parts = Vec::new();
            for value in args.iter() {
                parts.push(value.to_string()?);
            }
            let mut lines = sink.lock().unwrap_or_else(|p| p.into_inner());
            if lines.len() < MAX_LINES {
                lines.push(format!("{prefix} {}", parts.join(" ").replace('\n', " ")));
            }
            Ok(())
        })?;
        lua.globals().set(name, function)?;
    }
    lua.sandbox(true)?;
    let started = Instant::now();
    lua.set_interrupt(move |_| {
        if started.elapsed() > TIME_LIMIT {
            Err(mlua::Error::runtime("script stopped after 2 seconds"))
        } else {
            Ok(VmState::Continue)
        }
    });
    lua.load(source).set_name("Script").exec()
}

#[cfg(test)]
mod tests {
    use super::run;

    #[test]
    fn prints_errors_and_timeouts() {
        assert_eq!(run("print('a', 1)"), vec!["[Luau] a 1"]);
        assert!(run("error('boom')")[0].starts_with("[Error]"));
        assert!(run("while true do end")[0].contains("2 seconds"));
    }
}
