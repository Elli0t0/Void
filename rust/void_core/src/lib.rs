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
