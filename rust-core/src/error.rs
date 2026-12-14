// ============================================================================
// QPulse Music — Rust Core Engine
// Author : Muhammad Qhiran (Qhiran11) <muhammadqhiran@gmail.com>
// License: MIT
// ============================================================================

use serde::Serialize;
use thiserror::Error;

/// Unified error type for all QPulse Rust Core operations.
#[derive(Debug, Error)]
pub enum QPulseError {
    #[error("Engine has not been initialized")]
    NotInitialized,

    #[error("Database error: {0}")]
    Database(#[from] rusqlite::Error),

    #[error("I/O error: {0}")]
    Io(#[from] std::io::Error),

    #[error("Serialization error: {0}")]
    Serialization(#[from] serde_json::Error),

    #[error("Audio decode error: {0}")]
    AudioDecode(String),

    #[error("Invalid input: {0}")]
    InvalidInput(String),

    #[error("Not found: {0}")]
    NotFound(String),

    #[error("Internal lock error")]
    LockPoisoned,
}

pub type Result<T> = std::result::Result<T, QPulseError>;

/// Uniform JSON envelope returned across the JNI boundary so Kotlin callers
/// always receive structured success/error payloads without unchecked crashes.
#[derive(Debug, Serialize)]
pub struct CoreResponse<T: Serialize> {
    pub ok: bool,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub data: Option<T>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub error: Option<String>,
    pub elapsed_us: u64,
}

impl<T: Serialize> CoreResponse<T> {
    pub fn success(data: T, elapsed_us: u64) -> String {
        let resp = Self {
            ok: true,
            data: Some(data),
            error: None,
            elapsed_us,
        };
        serde_json::to_string(&resp)
            .unwrap_or_else(|e| format!(r#"{{"ok":false,"error":"{}","elapsed_us":0}}"#, e))
    }

    pub fn failure(err: impl ToString, elapsed_us: u64) -> String {
        let resp = CoreResponse::<()> {
            ok: false,
            data: None,
            error: Some(err.to_string()),
            elapsed_us,
        };
        serde_json::to_string(&resp)
            .unwrap_or_else(|_| r#"{"ok":false,"error":"Serialization failure","elapsed_us":0}"#.to_string())
    }
}
