uniffi::setup_scaffolding!();

#[uniffi::export]
pub fn core_version() -> String {
    format!("void_core {}", env!("CARGO_PKG_VERSION"))
}

#[cfg(test)]
mod tests {
    #[test]
    fn version_string() {
        assert_eq!(super::core_version(), "void_core 0.1.0");
    }
}
