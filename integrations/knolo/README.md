# Resona × Knolo: verified offline soundscape recipes

**Lane 3 — Knolo Open-Source Challenge | Apache-2.0**

Resona is an open-source Android app that synthesizes soundscapes entirely on-device. An agent retrieves a verified recipe from a local Knolo image, checks its sound layers, then returns the exact code for stock Resona v4.0.6. No app change or audio download is required.

- [Complete reproducible source bundle (ZIP)](resona-knolo-recipes.zip): original skills, recipes, runnable verification probe, portable receipts, and full README.
- [V5 image](skills.v5) · [pin](pin.json) · [policy](policy.json) · [license](LICENSE).
- **Rain without thunder / 静窗细雨:** [import code](rain-no-thunder.txt) · [JSON](rain-no-thunder.resona.json) · [receipt](quiet.receipt.json) · [verify](quiet.verify.json) · [cite](quiet.cite.json).
- **Rainstorm with thunder / 远雷雨幕:** [import code](rain-with-thunder.txt) · [JSON](rain-with-thunder.resona.json) · [receipt](storm.receipt.json) · [verify](storm.verify.json) · [cite](storm.cite.json).
- **No match:** [receipt](no-match.receipt.json) · [verify](no-match.verify.json) · [cite](no-match.cite.json).

The query `rain without thunder` can also match a storm candidate lexically. Inspect the decoded unmuted voice types: the accepted recipe contains RAIN and PINK_NOISE only. The storm recipe contains RAIN and THUNDER. A whale-call query returns no hits, so the library abstains. This is an integrity demonstration, not a medical efficacy claim.

## Reproduce

Extract the ZIP and in its directory run:

```sh
npm install --ignore-scripts --no-audit --no-fund
npm run verify
```

[Replay results](replay-test.txt): both exact recipe recoveries, no-match abstention, rejection of a valid wrong-query receipt, and rejection of a one-byte-modified image passed. The original, unchanged v4.0.6 Kotlin decoder also decoded both JSON and short codes, verified round trips and rendered 441,344 stereo frames per recipe with finite nonzero output; see [codec and DSP test](codec-dsp-test.txt). The Android UI and subjective listening quality were not tested here.

Image SHA-256: `ef3353d72602477e4938429351f1366744edf59c4e14e95a9a28519eb9db82db`

State root: `sha256-7347b2e3d99e005714b0573f0508d0a132b6478cb9babcc28cefa0ee06a7614d`

In the Resona [v4.0.6 app](https://github.com/JJJJJacobbbbb/resona/releases/tag/v4.0.6), copy the complete code into the recipe import field (配方导入). Adjust playback volume to preference. All recipe data is local; no recordings, credentials, private memory, or transcripts are included.

**AI disclosure:** an OpenAI assistant authored and locally tested the original pack on behalf of the human entrant @JJJJJacobbbbb, who authorized the submission under Apache-2.0.
