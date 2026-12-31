//! The browser's end of pairing: an iroh endpoint like the one in IrohTransport.kt, reduced to what a page needs.
//! A browser can't reach a phone directly, so everything goes through one of iroh's relays, which only ever see it encrypted.
//! What is said over it (pairing, stories) is in ../src/pair.js.
use std::cell::RefCell;

use iroh::{
    Endpoint, RelayMode, RelayUrl, SecretKey,
    defaults::prod,
    endpoint::{Connection, RecvStream, SendStream, presets},
};
use iroh_tickets::endpoint::EndpointTicket;
use wasm_bindgen::prelude::*;

const ALPN: &[u8] = b"guftagu/nurturer/1";

fn wrong(e: impl std::fmt::Display) -> JsError {
    JsError::new(&e.to_string())
}

/// This browser, as phones know it.
#[wasm_bindgen]
pub struct Node(Endpoint);

#[wasm_bindgen]
impl Node {
    /// Starts it with its [key] of 32 bytes. Ready once [online] is done.
    pub async fn start(key: &[u8]) -> Result<Node, JsError> {
        let key: [u8; 32] = key.try_into().map_err(wrong)?;
        // iroh ends its relays' names in a dot, which no Content-Security-Policy can allow. Without it they are the same servers.
        let relays: Vec<RelayUrl> = prod::default_relay_map().urls::<Vec<_>>().iter().filter_map(|u| u.as_str().replace(".link./", ".link/").parse().ok()).collect();
        let end = Endpoint::builder(presets::N0)
            .relay_mode(RelayMode::custom(relays))
            .secret_key(SecretKey::from_bytes(&key))
            .alpns(vec![ALPN.to_vec()])
            .bind()
            .await
            .map_err(wrong)?;
        Ok(Node(end))
    }

    /// Waits until a relay can be reached, however long that takes.
    pub async fn online(&self) {
        self.0.online().await
    }

    /// Where a phone finds this browser, for the code it scans.
    pub fn ticket(&self) -> String {
        EndpointTicket::from(self.0.addr()).to_string()
    }

    /// The next phone to call, or nothing once this has been closed. A call that fails on the way is skipped.
    pub async fn accept(&self) -> Option<Link> {
        loop {
            let Ok(call) = self.0.accept().await?.accept() else { continue };
            if let Ok(link) = call.await {
                return Some(Link(link));
            }
        }
    }

    pub async fn close(&self) {
        self.0.close().await
    }
}

/// A connection to one phone.
#[wasm_bindgen]
pub struct Link(Connection);

#[wasm_bindgen]
impl Link {
    /// Who it is. The handshake has proved it.
    pub fn id(&self) -> String {
        self.0.remote_id().to_string()
    }

    pub async fn open(&self) -> Result<Pipe, JsError> {
        self.0.open_bi().await.map(Pipe::new).map_err(wrong)
    }

    /// The next thing the phone has to say, or nothing once it has gone.
    pub async fn accept(&self) -> Option<Pipe> {
        self.0.accept_bi().await.ok().map(Pipe::new)
    }

    pub fn close(&self, why: &str) {
        self.0.close(0u32.into(), why.as_bytes())
    }
}

/// One exchange, both ways. Reads and writes may overlap, but not two of either.
#[wasm_bindgen]
pub struct Pipe {
    send: RefCell<Option<SendStream>>,
    recv: RefCell<Option<RecvStream>>,
}

impl Pipe {
    fn new((send, recv): (SendStream, RecvStream)) -> Self {
        Pipe { send: RefCell::new(Some(send)), recv: RefCell::new(Some(recv)) }
    }
}

#[wasm_bindgen]
impl Pipe {
    pub async fn write(&self, bytes: &[u8]) -> Result<(), JsError> {
        let mut send = self.send.take().ok_or_else(|| wrong("busy"))?;
        let done = send.write_all(bytes).await;
        self.send.replace(Some(send));
        done.map_err(wrong)
    }

    /// Exactly [count] bytes. The caller limits [count].
    pub async fn read(&self, count: usize) -> Result<Vec<u8>, JsError> {
        let mut recv = self.recv.take().ok_or_else(|| wrong("busy"))?;
        let mut bytes = vec![0; count];
        let done = recv.read_exact(&mut bytes).await;
        self.recv.replace(Some(recv));
        done.map_err(wrong)?;
        Ok(bytes)
    }

    /// Says that nothing more will be written.
    pub fn finish(&self) {
        if let Some(send) = self.send.borrow_mut().as_mut() {
            let _ = send.finish();
        }
    }
}

/// [text] as a QR code: how many squares wide it is, and then a 1 for each dark one, row by row.
#[wasm_bindgen]
pub fn qr(text: &str) -> Result<Vec<u8>, JsError> {
    let code = qrcodegen::QrCode::encode_text(text, qrcodegen::QrCodeEcc::Low).map_err(|_| wrong("too long"))?;
    let wide = code.size();
    let squares = (0..wide * wide).map(|i| code.get_module(i % wide, i / wide) as u8);
    Ok(std::iter::once(wide as u8).chain(squares).collect())
}
