#!/bin/sh
# Makes made/pair.js and made/pair_bg.wasm from src/lib.rs. They are kept in the repository, so that putting the web version online needs no Rust.
# Needs Rust with the wasm32-unknown-unknown target, clang, Node, and: cargo install wasm-bindgen-cli --version 0.2.132 --locked
set -e
cd "$(dirname "$0")"
# So that no folder of whoever builds it ends up in the file.
export RUSTFLAGS="--remap-path-prefix=${CARGO_HOME:-$HOME/.cargo}=/cargo --remap-path-prefix=$PWD=/pair --remap-path-prefix=$(rustc --print sysroot)=/rust"
cargo build --release --locked --target wasm32-unknown-unknown
wasm-bindgen --target web --no-typescript --out-dir made --out-name pair target/wasm32-unknown-unknown/release/guftagu_pair.wasm
npx -y -p binaryen@125.0.0 wasm-opt -Oz --all-features made/pair_bg.wasm -o made/pair_bg.wasm
