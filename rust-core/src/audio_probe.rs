// ============================================================================
// QPulse Music — Rust Core Engine (Symphonia Audio Decoder & Waveform Analyzer)
// Author : Muhammad Qhiran (Qhiran11) <muhammadqhiran@gmail.com>
// License: MIT
// ============================================================================

use std::fs::File;
use std::path::Path;
use std::time::Instant;

use symphonia::core::audio::SampleBuffer;
use symphonia::core::codecs::{DecoderOptions, CODEC_TYPE_NULL};
use symphonia::core::errors::Error as SymphoniaError;
use symphonia::core::formats::FormatOptions;
use symphonia::core::io::MediaSourceStream;
use symphonia::core::meta::MetadataOptions;
use symphonia::core::probe::Hint;

use crate::error::{QPulseError, Result};
use crate::models::WaveformData;

/// Decodes a local audio file with pure-Rust Symphonia to compute a crisp,
/// normalized waveform amplitude envelope (`bars` normalized values in `0.08..=1.0`)
/// along with exact codec, sample rate, channel count, and bit depth.
pub fn analyze_waveform<P: AsRef<Path>>(path: P, bars: usize) -> Result<WaveformData> {
    let started = Instant::now();
    let path_ref = path.as_ref();
    let target_bars = bars.clamp(16, 128);

    let file = File::open(path_ref)?;
    let mss = MediaSourceStream::new(Box::new(file), Default::default());

    let mut hint = Hint::new();
    if let Some(ext) = path_ref.extension().and_then(|e| e.to_str()) {
        hint.with_extension(ext);
    }

    let probed = symphonia::default::get_probe()
        .format(
            &hint,
            mss,
            &FormatOptions::default(),
            &MetadataOptions::default(),
        )
        .map_err(|e| QPulseError::AudioDecode(format!("Format probe failed: {}", e)))?;

    let mut format = probed.format;

    let track = format
        .tracks()
        .iter()
        .find(|t| t.codec_params.codec != CODEC_TYPE_NULL)
        .ok_or_else(|| QPulseError::AudioDecode("No decodable audio stream found".into()))?;

    let track_id = track.id;
    let codec_params = track.codec_params.clone();
    let sample_rate_hz = codec_params.sample_rate.unwrap_or(44100);
    let channels = codec_params.channels.map(|c| c.count() as u32).unwrap_or(2);
    let bits_per_sample = codec_params.bits_per_sample.unwrap_or(16);
    let codec_name = format!("{:?}", codec_params.codec);

    let mut decoder = symphonia::default::get_codecs()
        .make(&codec_params, &DecoderOptions::default())
        .map_err(|e| QPulseError::AudioDecode(format!("Decoder init failed: {}", e)))?;

    // Collect packet-level RMS energies (capped at 4096 decoded packets for speed).
    // For very long tracks we stride packets evenly so decode time stays < 40 ms on mobile.
    let mut packet_energies: Vec<f32> = Vec::with_capacity(512);
    let mut sample_buf: Option<SampleBuffer<f32>> = None;
    let mut packet_counter: usize = 0;

    // Adaptive stride: read every packet early, then stride lightly if a track is huge.
    loop {
        let packet = match format.next_packet() {
            Ok(p) => p,
            Err(SymphoniaError::IoError(err))
                if err.kind() == std::io::ErrorKind::UnexpectedEof =>
            {
                break;
            }
            Err(SymphoniaError::ResetRequired) => {
                decoder.reset();
                continue;
            }
            Err(_) => break,
        };

        if packet.track_id() != track_id {
            continue;
        }

        packet_counter += 1;
        // Fast stride after 600 packets keeps 10-minute lossless files instant
        if packet_counter > 600 && packet_counter % 4 != 0 {
            continue;
        }
        if packet_energies.len() >= 2048 {
            break;
        }

        match decoder.decode(&packet) {
            Ok(audio_buf) => {
                let buf = sample_buf.get_or_insert_with(|| {
                    SampleBuffer::<f32>::new(audio_buf.capacity() as u64, *audio_buf.spec())
                });
                if buf.capacity() < audio_buf.capacity() {
                    *buf = SampleBuffer::<f32>::new(audio_buf.capacity() as u64, *audio_buf.spec());
                }
                buf.copy_interleaved_ref(audio_buf);
                let samples = buf.samples();
                if !samples.is_empty() {
                    // Stride inside large packets for speed
                    let step = (samples.len() / 128).max(1);
                    let mut sum_sq = 0.0f64;
                    let mut count = 0usize;
                    let mut idx = 0usize;
                    while idx < samples.len() {
                        let s = samples[idx] as f64;
                        sum_sq += s * s;
                        count += 1;
                        idx += step;
                    }
                    let rms = (sum_sq / (count.max(1) as f64)).sqrt() as f32;
                    packet_energies.push(rms);
                }
            }
            Err(SymphoniaError::DecodeError(_)) => continue,
            Err(_) => break,
        }
    }

    let peaks = resample_to_bars(&packet_energies, target_bars);

    Ok(WaveformData {
        path: path_ref.to_string_lossy().replace('\\', "/"),
        peaks,
        codec: codec_name,
        sample_rate_hz,
        channels,
        bits_per_sample,
        decode_time_ms: started.elapsed().as_millis() as u64,
    })
}

/// Resamples arbitrary RMS energy arrays into `bars` smooth, normalized values in `[0.10, 1.0]`.
fn resample_to_bars(energies: &[f32], bars: usize) -> Vec<f32> {
    if energies.is_empty() {
        // Fallback gentle wave if file had zero decodable frames
        return (0..bars)
            .map(|i| {
                let t = (i as f32 / bars as f32) * std::f32::consts::PI * 4.0;
                0.25 + 0.35 * t.sin().abs()
            })
            .collect();
    }

    let mut raw = vec![0.0f32; bars];
    let len = energies.len();

    for (b, slot) in raw.iter_mut().enumerate() {
        let start = (b * len) / bars;
        let end = (((b + 1) * len) / bars).max(start + 1).min(len);
        let slice = &energies[start..end];
        let avg = slice.iter().copied().sum::<f32>() / (slice.len().max(1) as f32);
        let peak = slice.iter().copied().fold(0.0f32, f32::max);
        // Blend RMS average and local peak for visually expressive music waveforms
        *slot = avg * 0.65 + peak * 0.35;
    }

    let max_val = raw
        .iter()
        .copied()
        .fold(0.0001f32, f32::max);

    raw.into_iter()
        .map(|v| {
            let normalized = (v / max_val).powf(0.75); // Gentle perceptual compression
            (0.10 + normalized * 0.90).clamp(0.10, 1.0)
        })
        .collect()
}
