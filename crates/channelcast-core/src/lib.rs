//! ChannelCast core library: channel config, RSS/Atom fetch, SQLite cache, ranking.
//! Minimal NWS forecast JSON, live Weather dashboard (MLB/NHC), + personal Gannett HTML/sitemap support.

pub mod cache;
pub mod config;
pub mod error;
pub mod fetch;
pub mod floridatoday;
pub mod usatoday;
pub mod model;
pub mod nws;
pub mod weather;
pub mod rank;
pub mod sanitize;
pub mod excerpt;
pub mod image;
pub mod quotes;

pub use cache::Cache;
pub use config::{filter_by_keywords, Channel, ChannelConfig};
pub use error::{Error, Result};
pub use fetch::{fetch_channel_feeds, fetch_feed, parse_feed_bytes};
pub use floridatoday::{
    has_runtime_cookie as floridatoday_has_runtime_cookie, is_floridatoday_url,
    parse_article_body_bytes, parse_listing_bytes, parse_sitemap_bytes, resolve_cookie as floridatoday_resolve_cookie,
    set_runtime_cookie as floridatoday_set_runtime_cookie,
};
pub use usatoday::{
    filter_for_url as usatoday_filter_for_url, is_usatoday_url,
    parse_article_body_bytes as parse_usatoday_article_body_bytes,
    parse_listing_bytes as parse_usatoday_listing_bytes,
    parse_sitemap_bytes as parse_usatoday_sitemap_bytes, SitemapFilter as UsaTodaySitemapFilter,
};
pub use model::Article;
pub use nws::{is_nws_forecast_url, parse_nws_forecast_bytes};
pub use weather::{fetch_weather_dashboard, WeatherDashboard, WeatherDay, WeatherGraphic, WeatherHour, WeatherNow, WeatherTropical};
pub use rank::{dedupe_and_rank, filter_max_age};
pub use sanitize::{clean_summary, is_valid_article_url, sanitize_article, sanitize_articles, strip_tags};
pub use excerpt::{enrich_thin_summaries, extract_excerpt_from_html, needs_excerpt, MIN_GOOD_EXCERPT};
pub use quotes::{fetch_market_quotes, MarketQuotes, Quote};
pub use image::{extract_image_from_html, first_img_src, is_plausible_image_url};

use chrono::Duration;
use std::path::Path;

/// Every news channel: drop dated stories older than this — never pad a tab with stale items.
/// Undated stories are kept. (Weather uses its own dashboard path, not this function.)
pub const NEWS_MAX_AGE: Duration = Duration::days(7);

/// Load config, fetch a channel's feeds, dedupe/rank, optional keyword filter, optional cache.
pub fn headlines_for_channel(
    config: &ChannelConfig,
    channel_id: &str,
    limit: usize,
    cache_path: Option<&Path>,
) -> Result<Vec<Article>> {
    let channel = config.get(channel_id)?;
    let raw = fetch_channel_feeds(&channel.feeds, &channel.id)?;
    let cleaned = sanitize_articles(raw);
    let filtered = filter_by_keywords(cleaned, &channel.keywords);
    let mut ranked = dedupe_and_rank(filtered);

    // All channels: never pad with week-old+ stories just to fill the list.
    ranked = filter_max_age(ranked, NEWS_MAX_AGE);

    // Pull og:description / meta for thin blurbs AND og:image when MediaRSS was empty.
    // Applies to every channel (Top included). Pro Wrestling-quality prose is the blurb bar.
    // Budget is small so phone tabs stay snappy (Watchman especially).
    let enrich_n = ranked.len().min(limit.max(8).min(12));
    if enrich_n > 0 {
        excerpt::enrich_thin_summaries(&mut ranked[..enrich_n]);
    }

    if let Some(path) = cache_path {
        let cache = Cache::open(path)?;
        cache.upsert_articles(&ranked)?;
    }

    Ok(ranked.into_iter().take(limit).collect())
}
