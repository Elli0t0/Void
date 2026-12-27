uniffi::setup_scaffolding!();

#[uniffi::export]
pub fn core_version() -> String {
    format!("void_core {}", env!("CARGO_PKG_VERSION"))
}

#[derive(uniffi::Record)]
pub struct SearchItem {
    pub id: i64,
    pub title: String,
    pub artist: String,
    pub album: String,
}

/// Ranked instant search: returns matching ids, best first.
/// Title matches beat artist, artist beats album; prefix and
/// word-start matches beat plain substring matches.
#[uniffi::export]
pub fn search(query: String, items: Vec<SearchItem>) -> Vec<i64> {
    let query = query.trim().to_lowercase();
    if query.is_empty() {
        return Vec::new();
    }
    let mut scored: Vec<(i64, i64)> = items
        .iter()
        .filter_map(|item| {
            let score = field_score(&item.title, &query) * 3
                + field_score(&item.artist, &query) * 2
                + field_score(&item.album, &query);
            if score > 0 {
                Some((score, item.id))
            } else {
                None
            }
        })
        .collect();
    scored.sort_by(|a, b| b.0.cmp(&a.0));
    scored.into_iter().map(|(_, id)| id).collect()
}

fn field_score(field: &str, query: &str) -> i64 {
    let field = field.to_lowercase();
    if field == query {
        100
    } else if field.starts_with(query) {
        80
    } else if field
        .split(|c: char| !c.is_alphanumeric())
        .any(|word| word.starts_with(query))
    {
        60
    } else if field.contains(query) {
        40
    } else {
        0
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn item(id: i64, title: &str, artist: &str, album: &str) -> SearchItem {
        SearchItem {
            id,
            title: title.to_string(),
            artist: artist.to_string(),
            album: album.to_string(),
        }
    }

    #[test]
    fn version_string() {
        assert_eq!(core_version(), "void_core 0.1.0");
    }

    #[test]
    fn ranks_title_prefix_first() {
        let items = vec![
            item(1, "The Love Song", "Someone", "Album"),
            item(2, "Love Me Do", "The Beatles", "Please Please Me"),
            item(3, "Other", "Lover", "Album"),
        ];
        assert_eq!(search("love".to_string(), items), vec![2, 1, 3]);
    }

    #[test]
    fn empty_query_matches_nothing() {
        let items = vec![item(1, "Song", "Artist", "Album")];
        assert!(search("  ".to_string(), items).is_empty());
    }
}

/// Reduce PCM samples to `buckets` RMS amplitudes, normalized so
/// the loudest bucket is 1.0.
#[uniffi::export]
pub fn waveform_peaks(samples: Vec<f32>, buckets: u32) -> Vec<f32> {
    if buckets == 0 || samples.is_empty() {
        return vec![0.0; buckets as usize];
    }
    let per = (samples.len() as f64 / buckets as f64).ceil() as usize;
    let rms: Vec<f32> = (0..buckets as usize)
        .map(|i| {
            let start = (i * per).min(samples.len());
            let end = (start + per).min(samples.len());
            let slice = &samples[start..end];
            if slice.is_empty() {
                0.0
            } else {
                (slice.iter().map(|s| s * s).sum::<f32>() / slice.len() as f32).sqrt()
            }
        })
        .collect();
    let max = rms.iter().fold(0.0f32, |peak, value| peak.max(*value));
    if max <= 0.0 {
        return rms;
    }
    rms.iter().map(|value| (value / max).clamp(0.0, 1.0)).collect()
}

#[cfg(test)]
mod waveform_tests {
    use super::*;

    #[test]
    fn peaks_reduce() {
        let peaks = waveform_peaks(vec![0.0, 0.0, 1.0, 1.0], 2);
        assert_eq!(peaks, vec![0.0, 1.0]);
        assert_eq!(waveform_peaks(vec![], 3), vec![0.0, 0.0, 0.0]);
        assert_eq!(waveform_peaks(vec![1.0], 4).len(), 4);
        assert_eq!(waveform_peaks(vec![1.0; 95], 96).len(), 96);
        assert_eq!(waveform_peaks(vec![1.0; 96], 96).len(), 96);
        assert_eq!(waveform_peaks(vec![1.0; 191], 96).len(), 96);
    }
}

#[derive(uniffi::Record)]
pub struct LyricLine {
    pub time_ms: i64,
    pub text: String,
}

/// Parse LRC text into timed lines, sorted by time.
/// Supports [mm:ss], [mm:ss.xx], [mm:ss.xxx] and multiple stamps per line.
#[uniffi::export]
pub fn parse_lrc(content: String) -> Vec<LyricLine> {
    let mut lines = Vec::new();
    for raw in content.lines() {
        let mut rest = raw.trim();
        let mut stamps = Vec::new();
        while rest.starts_with('[') {
            let Some(end) = rest.find(']') else { break };
            let tag = &rest[1..end];
            if let Some(ms) = parse_stamp(tag) {
                stamps.push(ms);
            }
            rest = rest[end + 1..].trim_start();
        }
        if stamps.is_empty() {
            continue;
        }
        let text = strip_word_stamps(rest);
        for ms in stamps {
            lines.push(LyricLine {
                time_ms: ms,
                text: text.clone(),
            });
        }
    }
    lines.sort_by_key(|line| line.time_ms);
    lines
}

/// Remove enhanced-LRC word stamps like <00:12.34> from a line.
fn strip_word_stamps(text: &str) -> String {
    let mut out = String::new();
    let mut rest = text;
    while let Some(start) = rest.find('<') {
        out.push_str(&rest[..start]);
        let Some(end) = rest[start..].find('>') else {
            out.push_str(&rest[start..]);
            return out.trim().to_string();
        };
        let tag = &rest[start + 1..start + end];
        if parse_stamp(tag).is_none() {
            out.push_str(&rest[start..=start + end]);
        }
        rest = &rest[start + end + 1..];
    }
    out.push_str(rest);
    out.trim().to_string()
}

fn parse_stamp(tag: &str) -> Option<i64> {
    let (minutes, rest) = tag.split_once(':')?;
    let minutes: i64 = minutes.trim().parse().ok()?;
    let (seconds, fraction) = match rest.split_once('.') {
        Some((s, f)) => (s, f),
        None => (rest, "0"),
    };
    let seconds: i64 = seconds.trim().parse().ok()?;
    let mut fraction = fraction.trim().to_string();
    while fraction.len() < 3 {
        fraction.push('0');
    }
    let millis: i64 = fraction[..3].parse().ok()?;
    Some(minutes * 60_000 + seconds * 1_000 + millis)
}

#[cfg(test)]
mod lrc_tests {
    use super::*;

    #[test]
    fn parses_stamps() {
        let lines = parse_lrc(
            "[ti:Song]\n[00:12.50]Hello\n[01:02.345][02:00]World\nplain\n".to_string(),
        );
        assert_eq!(lines.len(), 3);
        assert_eq!(lines[0].time_ms, 12_500);
        assert_eq!(lines[0].text, "Hello");
        assert_eq!(lines[1].time_ms, 62_345);
        assert_eq!(lines[2].time_ms, 120_000);
    }
}

/// Extract unsynced lyrics (USLT) from ID3v2.3/2.4 tag bytes.
/// Returns empty string when absent.
#[uniffi::export]
pub fn id3_lyrics(bytes: Vec<u8>) -> String {
    if bytes.len() < 10 || &bytes[0..3] != b"ID3" {
        return String::new();
    }
    let version = bytes[3];
    let tag_size = ((bytes[6] as usize & 0x7f) << 21)
        | ((bytes[7] as usize & 0x7f) << 14)
        | ((bytes[8] as usize & 0x7f) << 7)
        | (bytes[9] as usize & 0x7f);
    let end = (10 + tag_size).min(bytes.len());
    let mut pos = 10;
    while pos + 10 <= end {
        let id = &bytes[pos..pos + 4];
        if id[0] == 0 {
            break;
        }
        let size = if version >= 4 {
            ((bytes[pos + 4] as usize & 0x7f) << 21)
                | ((bytes[pos + 5] as usize & 0x7f) << 14)
                | ((bytes[pos + 6] as usize & 0x7f) << 7)
                | (bytes[pos + 7] as usize & 0x7f)
        } else {
            u32::from_be_bytes([
                bytes[pos + 4],
                bytes[pos + 5],
                bytes[pos + 6],
                bytes[pos + 7],
            ]) as usize
        };
        let frame_start = pos + 10;
        let frame_end = (frame_start + size).min(end);
        if id == b"USLT" && frame_end > frame_start + 4 {
            return decode_uslt(&bytes[frame_start..frame_end]);
        }
        pos = frame_start + size;
    }
    String::new()
}

fn decode_uslt(frame: &[u8]) -> String {
    // encoding(1) + language(3) + descriptor(null-terminated) + text
    let encoding = frame[0];
    let rest = &frame[4..];
    let text = match encoding {
        1 | 2 => {
            // UTF-16: descriptor ends at double null
            let mut i = 0;
            while i + 1 < rest.len() && !(rest[i] == 0 && rest[i + 1] == 0) {
                i += 2;
            }
            let body = &rest[(i + 2).min(rest.len())..];
            let units: Vec<u16> = body
                .chunks_exact(2)
                .map(|pair| {
                    if encoding == 1 && body.len() >= 2 && body[0] == 0xFE && body[1] == 0xFF {
                        u16::from_be_bytes([pair[0], pair[1]])
                    } else {
                        u16::from_le_bytes([pair[0], pair[1]])
                    }
                })
                .collect();
            String::from_utf16_lossy(&units)
        }
        _ => {
            let start = rest.iter().position(|b| *b == 0).map(|i| i + 1).unwrap_or(0);
            String::from_utf8_lossy(&rest[start..]).into_owned()
        }
    };
    text.trim_matches('\u{feff}').trim().to_string()
}

#[cfg(test)]
mod id3_tests {
    use super::*;

    #[test]
    fn extracts_uslt() {
        let mut frame = Vec::new();
        frame.extend_from_slice(b"USLT");
        let body: Vec<u8> = {
            let mut b = vec![3u8];
            b.extend_from_slice(b"eng");
            b.push(0);
            b.extend_from_slice(b"Hello lyrics");
            b
        };
        frame.extend_from_slice(&(body.len() as u32).to_be_bytes());
        frame.extend_from_slice(&[0, 0]);
        frame.extend_from_slice(&body);
        let mut tag = Vec::new();
        tag.extend_from_slice(b"ID3");
        tag.extend_from_slice(&[3, 0, 0]);
        let size = frame.len();
        tag.push(((size >> 21) & 0x7f) as u8);
        tag.push(((size >> 14) & 0x7f) as u8);
        tag.push(((size >> 7) & 0x7f) as u8);
        tag.push((size & 0x7f) as u8);
        tag.extend_from_slice(&frame);
        assert_eq!(id3_lyrics(tag), "Hello lyrics");
        assert_eq!(id3_lyrics(vec![1, 2, 3]), "");
    }
}

pub struct Biquad {
    b0: f32,
    b1: f32,
    b2: f32,
    a1: f32,
    a2: f32,
    z1: f32,
    z2: f32,
}

impl Biquad {
    pub fn peaking(rate: f32, freq: f32, q: f32, gain_db: f32) -> Self {
        let a = 10f32.powf(gain_db / 40.0);
        let w = std::f32::consts::TAU * freq / rate;
        let alpha = w.sin() / (2.0 * q);
        let a0 = 1.0 + alpha / a;
        Self {
            b0: (1.0 + alpha * a) / a0,
            b1: -2.0 * w.cos() / a0,
            b2: (1.0 - alpha * a) / a0,
            a1: -2.0 * w.cos() / a0,
            a2: (1.0 - alpha / a) / a0,
            z1: 0.0,
            z2: 0.0,
        }
    }

    #[inline]
    pub fn process(&mut self, x: f32) -> f32 {
        let y = self.b0 * x + self.z1;
        self.z1 = self.b1 * x - self.a1 * y + self.z2;
        self.z2 = self.b2 * x - self.a2 * y;
        y
    }
}

const EQ_FREQS: [f32; 10] = [
    31.0, 62.0, 125.0, 250.0, 500.0, 1000.0, 2000.0, 4000.0, 8000.0, 16000.0,
];

/// 10-band EQ. State per channel (max 2).
#[derive(uniffi::Object)]
pub struct Equalizer {
    inner: std::sync::Mutex<EqState>,
}

struct EqState {
    rate: f32,
    gains: [f32; 10],
    filters: [[Option<Biquad>; 10]; 2],
}

#[uniffi::export]
impl Equalizer {
    #[uniffi::constructor]
    pub fn new() -> std::sync::Arc<Self> {
        std::sync::Arc::new(Self {
            inner: std::sync::Mutex::new(EqState {
                rate: 44100.0,
                gains: [0.0; 10],
                filters: [
                    [None, None, None, None, None, None, None, None, None, None],
                    [None, None, None, None, None, None, None, None, None, None],
                ],
            }),
        })
    }

    pub fn set_gains(&self, gains: Vec<f32>) {
        let mut state = self.inner.lock().unwrap();
        for (i, gain) in gains.iter().take(10).enumerate() {
            state.gains[i] = gain.clamp(-12.0, 12.0);
        }
        state.rebuild();
    }

    pub fn set_rate(&self, rate: f32) {
        let mut state = self.inner.lock().unwrap();
        if (state.rate - rate).abs() > 1.0 {
            state.rate = rate;
            state.rebuild();
        }
    }

    /// Process interleaved samples in place semantics (returns new vec).
    pub fn process(&self, samples: Vec<f32>, channels: u32) -> Vec<f32> {
        let mut state = self.inner.lock().unwrap();
        if state.gains.iter().all(|gain| *gain == 0.0) {
            return samples;
        }
        let channels = channels.clamp(1, 2) as usize;
        let mut out = samples;
        for (index, sample) in out.iter_mut().enumerate() {
            let channel = index % channels;
            let mut value = *sample;
            for band in 0..10 {
                if let Some(filter) = &mut state.filters[channel][band] {
                    value = filter.process(value);
                }
            }
            *sample = value.clamp(-1.0, 1.0);
        }
        out
    }
}

impl EqState {
    fn rebuild(&mut self) {
        for channel in 0..2 {
            for band in 0..10 {
                self.filters[channel][band] = if self.gains[band] == 0.0 {
                    None
                } else {
                    Some(Biquad::peaking(
                        self.rate,
                        EQ_FREQS[band],
                        1.41,
                        self.gains[band],
                    ))
                };
            }
        }
    }
}

#[cfg(test)]
mod eq_tests {
    use super::*;

    #[test]
    fn flat_eq_is_identity() {
        let eq = Equalizer::new();
        assert_eq!(eq.process(vec![0.5, -0.5], 2), vec![0.5, -0.5]);
    }

    #[test]
    fn boost_changes_signal() {
        let eq = Equalizer::new();
        eq.set_gains(vec![0.0, 0.0, 0.0, 0.0, 0.0, 12.0, 0.0, 0.0, 0.0, 0.0]);
        let input: Vec<f32> = (0..4410)
            .map(|i| (i as f32 * std::f32::consts::TAU * 1000.0 / 44100.0).sin() * 0.5)
            .collect();
        let output = eq.process(input.clone(), 1);
        let in_peak = input.iter().fold(0.0f32, |p, s| p.max(s.abs()));
        let out_peak = output.iter().fold(0.0f32, |p, s| p.max(s.abs()));
        assert!(out_peak > in_peak);
    }
}

/// Smart shuffle: order indices so same artist/album are spread apart.
/// `keys` holds "artist|album" per song. Deterministic for a given seed.
#[uniffi::export]
pub fn smart_shuffle(keys: Vec<String>, seed: u64) -> Vec<u32> {
    let mut rng = seed.max(1);
    let mut next = move || {
        rng ^= rng << 13;
        rng ^= rng >> 7;
        rng ^= rng << 17;
        rng
    };
    let mut remaining: Vec<usize> = (0..keys.len()).collect();
    let mut result: Vec<u32> = Vec::with_capacity(keys.len());
    let mut last_key = String::new();
    while !remaining.is_empty() {
        // Prefer the most frequent remaining key that is not last,
        // random among its songs. Keeps same artist/album apart.
        let mut counts: std::collections::HashMap<&str, usize> =
            std::collections::HashMap::new();
        for index in &remaining {
            *counts.entry(keys[*index].as_str()).or_insert(0) += 1;
        }
        let best = counts
            .iter()
            .filter(|(key, _)| **key != last_key)
            .map(|(_, count)| *count)
            .max()
            .unwrap_or(0);
        let candidates: Vec<usize> = remaining
            .iter()
            .copied()
            .filter(|index| {
                keys[*index] != last_key
                    && counts[keys[*index].as_str()] == best
            })
            .collect();
        let pool = if candidates.is_empty() {
            &remaining
        } else {
            &candidates
        };
        let pick = pool[(next() % pool.len() as u64) as usize];
        last_key = keys[pick].clone();
        result.push(pick as u32);
        remaining.retain(|index| *index != pick);
    }
    result
}

#[cfg(test)]
mod shuffle_tests {
    use super::*;

    #[test]
    fn shuffle_is_permutation_and_spreads() {
        let keys: Vec<String> = vec![
            "a|x".into(),
            "a|x".into(),
            "a|x".into(),
            "b|y".into(),
            "b|y".into(),
            "c|z".into(),
        ];
        let order = smart_shuffle(keys.clone(), 42);
        let mut sorted = order.clone();
        sorted.sort();
        assert_eq!(sorted, vec![0, 1, 2, 3, 4, 5]);
        for pair in order.windows(2) {
            assert_ne!(keys[pair[0] as usize], keys[pair[1] as usize]);
        }
    }
}

/// ReplayGain track gain in dB from ID3 TXXX / Vorbis comment bytes.
/// Returns 0.0 when absent.
#[uniffi::export]
pub fn replaygain_db(bytes: Vec<u8>) -> f32 {
    let text = String::from_utf8_lossy(&bytes).to_uppercase();
    for key in ["REPLAYGAIN_TRACK_GAIN", "REPLAYGAIN_ALBUM_GAIN"] {
        if let Some(start) = text.find(key) {
            let rest = &text[start + key.len()..];
            let mut number = String::new();
            let mut seen_digit = false;
            for ch in rest.chars().take(40) {
                if ch.is_ascii_digit() || ch == '.' || (ch == '-' && !seen_digit) {
                    number.push(ch);
                    if ch.is_ascii_digit() {
                        seen_digit = true;
                    }
                } else if seen_digit {
                    break;
                }
            }
            if let Ok(value) = number.parse::<f32>() {
                return value.clamp(-24.0, 24.0);
            }
        }
    }
    0.0
}

#[cfg(test)]
mod replaygain_tests {
    use super::*;

    #[test]
    fn parses_track_gain() {
        let bytes = b"TXXX\0REPLAYGAIN_TRACK_GAIN\0-6.50 dB".to_vec();
        assert_eq!(replaygain_db(bytes), -6.5);
        assert_eq!(replaygain_db(b"nothing".to_vec()), 0.0);
    }
}

/// Loudness gain in dB to reach -14 dBFS RMS from analyzed samples.
#[uniffi::export]
pub fn loudness_gain_db(samples: Vec<f32>) -> f32 {
    if samples.is_empty() {
        return 0.0;
    }
    let mean_square =
        samples.iter().map(|s| s * s).sum::<f32>() / samples.len() as f32;
    if mean_square <= 0.0 {
        return 0.0;
    }
    let rms_db = 10.0 * mean_square.log10();
    (-14.0 - rms_db).clamp(-12.0, 12.0)
}

#[cfg(test)]
mod loudness_tests {
    use super::*;

    #[test]
    fn quiet_signal_gets_boost() {
        assert!(loudness_gain_db(vec![0.01; 1000]) > 0.0);
        assert_eq!(loudness_gain_db(vec![]), 0.0);
    }
}

/// Most "colourful and common" colour of a small ARGB thumbnail.
#[uniffi::export]
pub fn accent_color(pixels: Vec<u32>) -> u32 {
    let mut bins = vec![(0f32, 0f32, 0f32, 0f32); 4096];
    for p in pixels {
        let (r, g, b) = ((p >> 16) & 255, (p >> 8) & 255, p & 255);
        let max = r.max(g).max(b) as f32;
        let min = r.min(g).min(b) as f32;
        let sat = if max > 0.0 { (max - min) / max } else { 0.0 };
        if max < 48.0 || sat < 0.25 {
            continue;
        }
        let w = sat * (max / 255.0);
        let i = (((r >> 4) << 8) | ((g >> 4) << 4) | (b >> 4)) as usize;
        let e = &mut bins[i];
        e.0 += w;
        e.1 += r as f32 * w;
        e.2 += g as f32 * w;
        e.3 += b as f32 * w;
    }
    let best = bins.iter().max_by(|a, b| a.0.total_cmp(&b.0)).unwrap();
    if best.0 == 0.0 {
        return 0xFF8AB4F8;
    }
    let c = |v: f32| (v / best.0) as u32;
    0xFF00_0000 | (c(best.1) << 16) | (c(best.2) << 8) | c(best.3)
}

#[cfg(test)]
mod accent_tests {
    use super::*;

    #[test]
    fn picks_colourful() {
        let mut px = vec![0xFF202020u32; 100];
        px.extend(vec![0xFFFF00FFu32; 100]);
        let c = accent_color(px);
        assert!(c >> 16 & 255 > 150);
        assert_eq!(accent_color(vec![]), 0xFF8AB4F8);
        let mut dark = vec![0xFF000000u32; 1000];
        dark.extend(vec![0xFF00C853u32; 10]);
        let g = accent_color(dark);
        assert!(g >> 8 & 255 > 150, "green wins over black: {g:x}");
    }
}
