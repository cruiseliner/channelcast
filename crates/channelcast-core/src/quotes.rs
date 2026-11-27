//! Markets quotes: delayed index/stock quotes (Yahoo chart API, unofficial) + crypto (CoinGecko).

use crate::error::{Error, Result};
use serde_json::Value;
use std::time::Duration;

const UA: &str = "Mozilla/5.0 (Linux; Android 14) ChannelCast";

#[derive(Debug, Clone, PartialEq)]
pub struct Quote {
    /// Short display symbol (e.g. "NASDAQ", "TSLA", "BTC").
    pub symbol: String,
    pub name: String,
    pub price: f64,
    /// Percent change (day for stocks/indices, 24h for crypto).
    pub change_pct: Option<f64>,
    /// "index" | "stock" | "crypto".
    pub kind: String,
    /// True for exchange quotes (Yahoo delayed); false for crypto spot.
    pub delayed: bool,
}

#[derive(Debug, Clone, Default)]
pub struct MarketQuotes {
    pub indices: Vec<Quote>,
    pub ticker: Vec<Quote>,
    /// Per-source failures (partial results still returned).
    pub errors: Vec<String>,
}

const INDICES: &[(&str, &str, &str)] = &[("^IXIC", "NASDAQ", "Nasdaq Composite"), ("^DJI", "DOW", "Dow Jones")];
const STOCKS: &[(&str, &str, &str)] = &[("SPCX", "SPCX", "SpaceX"), ("TSLA", "TSLA", "Tesla")];
const CRYPTO: &[(&str, &str, &str)] = &[
    ("bitcoin", "BTC", "Bitcoin"),
    ("ethereum", "ETH", "Ethereum"),
    ("tellor", "TRB", "Tellor"),
    ("polkadot", "DOT", "Polkadot"),
    ("polygon-ecosystem-token", "POL", "Polygon"),
    ("aave", "AAVE", "Aave"),
    ("loopring", "LRC", "Loopring"),
    ("filecoin", "FIL", "Filecoin"),
];

fn client() -> Result<reqwest::blocking::Client> {
    reqwest::blocking::Client::builder()
        .user_agent(UA)
        .timeout(Duration::from_secs(10))
        .build()
        .map_err(|e| Error::Other(format!("http client: {e}")))
}

fn get_json(c: &reqwest::blocking::Client, url: &str) -> Result<Value> {
    let r = c.get(url).send().map_err(|e| Error::Other(format!("{url}: {e}")))?;
    if !r.status().is_success() {
        return Err(Error::Other(format!("{url}: HTTP {}", r.status())));
    }
    let b = r.bytes().map_err(|e| Error::Other(format!("{url}: {e}")))?;
    serde_json::from_slice(&b).map_err(|e| Error::Other(format!("{url}: {e}")))
}

/// Parse a Yahoo v8 chart response's `meta` into (price, change_pct).
pub fn parse_yahoo_chart(v: &Value) -> Option<(f64, Option<f64>)> {
    let meta = v.pointer("/chart/result/0/meta")?;
    let price = meta.get("regularMarketPrice")?.as_f64()?;
    let pct = meta.get("regularMarketChangePercent").and_then(Value::as_f64).or_else(|| {
        let prev = meta.get("chartPreviousClose").or(meta.get("previousClose"))?.as_f64()?;
        (prev > 0.0).then(|| (price - prev) / prev * 100.0)
    });
    Some((price, pct))
}

fn yahoo(c: &reqwest::blocking::Client, sym: &str) -> Result<(f64, Option<f64>)> {
    let enc = sym.replace('^', "%5E");
    let url = format!("https://query1.finance.yahoo.com/v8/finance/chart/{enc}?range=1d&interval=1d");
    let v = get_json(c, &url)?;
    parse_yahoo_chart(&v).ok_or_else(|| Error::Other(format!("yahoo {sym}: no price")))
}

/// Fetch indices + ticker. Never fails wholesale; missing symbols are reported in `errors`.
pub fn fetch_market_quotes() -> Result<MarketQuotes> {
    let c = client()?;
    let mut out = MarketQuotes::default();
    let stock = |out: &mut MarketQuotes, list: &[(&str, &str, &str)], kind: &str, idx: bool| {
        for (sym, short, name) in list {
            match yahoo(&c, sym) {
                Ok((price, change_pct)) => {
                    let q = Quote { symbol: short.to_string(), name: name.to_string(), price, change_pct, kind: kind.into(), delayed: true };
                    if idx { out.indices.push(q) } else { out.ticker.push(q) }
                }
                Err(e) => out.errors.push(e.to_string()),
            }
        }
    };
    stock(&mut out, INDICES, "index", true);
    stock(&mut out, STOCKS, "stock", false);

    let ids: Vec<&str> = CRYPTO.iter().map(|c| c.0).collect();
    let url = format!(
        "https://api.coingecko.com/api/v3/simple/price?ids={}&vs_currencies=usd&include_24hr_change=true",
        ids.join(",")
    );
    match get_json(&c, &url) {
        Ok(v) => {
            for (id, short, name) in CRYPTO {
                match v.get(id).and_then(|o| o.get("usd")).and_then(Value::as_f64) {
                    Some(price) => out.ticker.push(Quote {
                        symbol: short.to_string(),
                        name: name.to_string(),
                        price,
                        change_pct: v.get(id).and_then(|o| o.get("usd_24h_change")).and_then(Value::as_f64),
                        kind: "crypto".into(),
                        delayed: false,
                    }),
                    None => out.errors.push(format!("coingecko {id}: missing")),
                }
            }
        }
        Err(e) => out.errors.push(e.to_string()),
    }
    if out.indices.is_empty() && out.ticker.is_empty() {
        return Err(Error::Other(format!("all quote sources failed: {}", out.errors.join("; "))));
    }
    Ok(out)
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn parses_yahoo_meta() {
        let v: Value = serde_json::from_str(r#"{"chart":{"result":[{"meta":{"regularMarketPrice":100.0,"chartPreviousClose":80.0}}]}}"#).unwrap();
        let (p, pct) = parse_yahoo_chart(&v).unwrap();
        assert_eq!(p, 100.0);
        assert!((pct.unwrap() - 25.0).abs() < 1e-9);
    }
}
