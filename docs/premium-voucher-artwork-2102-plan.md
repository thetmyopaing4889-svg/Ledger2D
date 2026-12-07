# Voucher artwork refinements from #2102
Base 4642dba19538ee49371ab751af387b7aa6462fab. Demo branch only. Keep original 1080x1920 page, 495px source column, 568..1664 data bounds, row measures, paginator, selected-entry calculations, last-only totals, and Gallery export. No other features.
- Preserve artwork proportions with a three-part panorama (outer thirds isotropic, only quiet center stretch); background cover, watermark fit. Keep the header compact. Use the existing Home asset only as fallback.
- Keep fixed card and footer zones: data ends 1664, totals inside 1686..1808, frame ends 1814, footer starts 1818. Draw footer after table and before page-number pill; no overlap with transaction data or total. No rebalancing pages.
- Watermark alpha tuned for transparent approved PNG, centered under data. Add small vector cherry ornaments either side of page number and below header; no emoji.
- Add tests for aspect geometry, separation and preservation of measured rows. Existing screenshot-like rendering test does not prove physical visual quality.
- Approved binary package prepared externally. GitHub connector accepts base64 strings but no local file/attachment upload bridge. Keep exact expected paths under app/src/main/assets/voucher/. If files still absent, report this explicitly; do not claim final design or change another feature as workaround.
