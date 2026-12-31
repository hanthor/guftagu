//! A learner's phone for tests: it does what IrohTransport.kt does when it scans a laptop's code and is sent stories.
//! It also runs the relay in between, so that nothing leaves the machine. Tell it things on standard input, and it says what
//! happened on standard output, one JSON object a line.
//!   scan <pairing link>   pair, as after scanning the code
//!   again                 reconnect to the laptop it knows
//!   start                 begin a two-phone activity
//!   offer                 offer a story of its own
//!   leave                 hang up
use std::{collections::BTreeMap, net::Ipv4Addr};

use iroh::{
    Endpoint, EndpointAddr, RelayMode, RelayUrl, SecretKey,
    endpoint::{Connection, RecvStream, SendStream, presets},
    tls::CaTlsConfig,
};
use iroh_relay::server::{CertConfig, RelayConfig, Server, TlsConfig, testing};
use iroh_tickets::endpoint::EndpointTicket;
use serde_json::{Value, json};
use sha2::{Digest, Sha256};
use tokio::io::{AsyncBufReadExt, BufReader};

type Res<T> = Result<T, Box<dyn std::error::Error + Send + Sync>>;
const ALPN: &[u8] = b"guftagu/nurturer/1";

fn tell(v: Value) {
    println!("{v}");
}

async fn write(send: &mut SendStream, frame: Value) -> Res<()> {
    let body = frame.to_string().into_bytes();
    send.write_all(&(body.len() as u32).to_be_bytes()).await?;
    send.write_all(&body).await?;
    Ok(())
}

async fn exact(recv: &mut RecvStream, count: usize) -> Res<Vec<u8>> {
    let mut bytes = vec![0; count];
    recv.read_exact(&mut bytes).await?;
    Ok(bytes)
}

async fn framed(recv: &mut RecvStream) -> Res<Value> {
    let head = exact(recv, 4).await?;
    let count = u32::from_be_bytes(head.try_into().unwrap()) as usize;
    assert!((1..=1_048_576).contains(&count), "a frame of {count} bytes");
    Ok(serde_json::from_slice(&exact(recv, count).await?)?)
}

/// Takes in sound of the size and checksum that [offer] promises, and keeps it in [dir].
async fn sound(recv: &mut RecvStream, offer: &Value, name: &str, dir: &str) -> Res<String> {
    let bytes = exact(recv, offer["bytes"].as_u64().unwrap() as usize).await?;
    let sum: String = Sha256::digest(&bytes).iter().map(|b| format!("{b:02x}")).collect();
    assert_eq!(offer["sha256"], sum, "checksum");
    let file = format!("{dir}/{name}.{}", offer["audioExt"].as_str().unwrap());
    std::fs::write(&file, bytes)?;
    Ok(file)
}

async fn answer(mut send: SendStream, mut recv: RecvStream, dir: String) -> Res<()> {
    let frame = framed(&mut recv).await?;
    match frame["type"].as_str().unwrap_or_default() {
        "STORY_OFFER" => {
            write(&mut send, json!({"type": "STORY_ACCEPT", "id": frame["id"], "accepted": true, "reason": ""})).await?;
            let file = sound(&mut recv, &frame, frame["id"].as_str().unwrap(), &dir).await?;
            let story = framed(&mut recv).await?;
            write(&mut send, json!({"type": "STORY_ACK", "id": frame["id"], "received": true, "reason": ""})).await?;
            tell(json!({"event": "story", "offer": frame, "story": story, "file": file}));
        }
        "CLARIFICATION_CLIP" => {
            let id = frame["clarificationId"].clone();
            let file = sound(&mut recv, &frame, id.as_str().unwrap(), &dir).await?;
            write(&mut send, json!({"type": "STORY_ACK", "id": id, "received": true, "reason": ""})).await?;
            tell(json!({"event": "clip", "frame": frame, "file": file}));
        }
        _ => tell(json!({"event": "frame", "frame": frame})),
    }
    send.finish()?;
    // The stream has to live until the laptop has read the last of it.
    let _ = send.stopped().await;
    Ok(())
}

async fn meet(end: &Endpoint, addr: EndpointAddr, nonce: &str, dir: &str) -> Res<Option<Connection>> {
    let link = end.connect(addr, ALPN).await?;
    let (mut send, mut recv) = link.open_bi().await?;
    write(&mut send, json!({"type": "HELLO", "version": 1, "role": "learner", "alias": "Learner", "script": "hi", "nonce": nonce, "phase": 1, "spectrum": 2})).await?;
    send.finish()?;
    let ack = framed(&mut recv).await?;
    if ack["accepted"] != true {
        tell(json!({"event": "refused", "ack": ack}));
        return Ok(None);
    }
    tell(json!({"event": "connected", "ack": ack}));
    let (on, dir) = (link.clone(), dir.to_string());
    tokio::spawn(async move {
        while let Ok((send, recv)) = on.accept_bi().await {
            let dir = dir.clone();
            tokio::spawn(async move {
                if let Err(e) = answer(send, recv, dir).await {
                    tell(json!({"event": "failed", "why": e.to_string()}));
                }
            });
        }
        tell(json!({"event": "gone"}));
    });
    Ok(Some(link))
}

#[tokio::main]
async fn main() -> Res<()> {
    let dir = std::env::args().nth(1).expect("a folder for what arrives");
    let (_, server_config) = testing::self_signed_tls_certs_and_config();
    let mut relay = RelayConfig::new((Ipv4Addr::LOCALHOST, 0));
    relay.tls = Some(TlsConfig::new((Ipv4Addr::LOCALHOST, 0), CertConfig::Manual { server_config }));
    let mut config = testing::server_config();
    config.relay = Some(relay);
    let server = Server::spawn(config).await?;
    let port = server.https_addr().unwrap().port();
    let url: RelayUrl = format!("https://localhost:{port}/").parse()?;
    let end = Endpoint::builder(presets::Minimal)
        .secret_key(SecretKey::generate())
        .relay_mode(RelayMode::custom([url.clone()]))
        .ca_tls_config(CaTlsConfig::insecure_skip_verify())
        .bind()
        .await?;
    end.online().await;
    tell(json!({"event": "ready", "port": port}));

    let mut known: Option<EndpointAddr> = None;
    let mut link: Option<Connection> = None;
    let mut lines = BufReader::new(tokio::io::stdin()).lines();
    while let Some(line) = lines.next_line().await? {
        let (word, rest) = line.split_once(' ').unwrap_or((&line, ""));
        let done: Res<()> = async {
            match word {
                "scan" => {
                    let parts: BTreeMap<&str, &str> = rest.strip_prefix("guftagu://pair/v1?").ok_or("not a pairing link")?.split('&').filter_map(|p| p.split_once('=')).collect();
                    let told: EndpointTicket = parts["t"].parse()?;
                    let told = told.endpoint_addr().clone();
                    // The laptop's relay goes by its public name, which only the browser under test finds here.
                    tell(json!({"event": "code", "relays": told.relay_urls().map(|u| u.to_string()).collect::<Vec<_>>(), "role": parts["r"], "script": parts["s"], "alias": parts["n"]}));
                    let addr = EndpointAddr::new(told.id).with_relay_url(url.clone());
                    link = meet(&end, addr.clone(), parts["c"], &dir).await?;
                    if link.is_some() { known = Some(addr) }
                }
                "again" => link = meet(&end, known.clone().ok_or("nobody is known")?, "", &dir).await?,
                "start" | "offer" => {
                    let frame = if word == "start" { json!({"type": "SESSION_START", "sessionId": "sess_1", "hostRole": "learner", "mode": "point"}) }
                        else { json!({"type": "STORY_OFFER", "id": "private_1_abcdef", "title": "x", "bytes": 5, "sha256": "x"}) };
                    let (mut send, mut recv) = link.as_ref().ok_or("not connected")?.open_bi().await?;
                    write(&mut send, frame).await?;
                    if word == "offer" { tell(json!({"event": "answer", "frame": framed(&mut recv).await?})) }
                    send.finish()?;
                }
                "leave" => if let Some(l) = link.take() { l.close(0u32.into(), b"") },
                _ => return Err("what?".into()),
            }
            Ok(())
        }.await;
        if let Err(e) = done { tell(json!({"event": "failed", "why": e.to_string()})) }
    }
    end.close().await;
    Ok(())
}
