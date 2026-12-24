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

/// Reduce PCM samples (interleaved, -1..1) to `buckets` peak amplitudes.
#[uniffi::export]
pub fn waveform_peaks(samples: Vec<f32>, buckets: u32) -> Vec<f32> {
    if buckets == 0 || samples.is_empty() {
        return vec![0.0; buckets as usize];
    }
    let per = (samples.len() as f64 / buckets as f64).ceil() as usize;
    (0..buckets as usize)
        .map(|i| {
            samples[i * per..((i + 1) * per).min(samples.len())]
                .iter()
                .fold(0.0f32, |peak, s| peak.max(s.abs()))
                .clamp(0.0, 1.0)
        })
        .collect()
}

#[cfg(test)]
mod waveform_tests {
    use super::*;

    #[test]
    fn peaks_reduce() {
        let peaks = waveform_peaks(vec![0.1, -0.9, 0.2, 0.3], 2);
        assert_eq!(peaks, vec![0.9, 0.3]);
        assert_eq!(waveform_peaks(vec![], 3), vec![0.0, 0.0, 0.0]);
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
        for ms in stamps {
            lines.push(LyricLine {
                time_ms: ms,
                text: rest.to_string(),
            });
        }
    }
    lines.sort_by_key(|line| line.time_ms);
    lines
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
