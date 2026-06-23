# Add "Round amount to" privacy control on the Create Offer screen

## Summary

Add a small **"Round amount to"** dropdown to the maker's **Create Offer** screen that lets the user round the *Amount in &lt;fiat&gt; to receive* to a coarser, common-looking figure (e.g. `302 → 300`) for privacy. The control sits next to the existing privacy icon in that field and reuses Bisq's existing amount-rounding machinery.

Background discussion: [bisq-network/bisq#1511](https://github.com/bisq-network/bisq/issues/1511) ("round fiat values for privacy"). The conclusion that already landed in code is that **rounding for privacy is desirable and is applied to the actual transferred amount** — Bisq already rounds every fiat trade to whole units (`factor = 1`) and shows the popover *"The amount was rounded to increase the privacy of your trade."* This proposal exposes the already-existing `factor` parameter as an opt-in, coarser, per-offer choice.

## Mock-up

![Round amount to mock-up](./round-amount-mockup.png)

*Option A — single icon-dropdown beside the privacy icon, spreadsheet-toolbar style. Open menu shows the granularity options; "Nearest 100" selected rounds 302 → 300.*

## Final decisions (spec)

**Placement & pattern**
- Location: **inside the "Amount in &lt;fiat&gt; to receive" field**, immediately to the right of the existing privacy icon. No changes to the Advanced-options layout.
- UI pattern: **Option A — a single icon `MenuButton`** with a chevron, spreadsheet-toolbar style. Its face doubles as a status indicator of the active granularity (e.g. `·00 ▾`).
- The existing privacy popover (`offerbook.info.roundedFiatVolume`) is **unchanged**.

**Options (factor values)**

| Display | factor | Result for the screenshot |
|---|---|---|
| No rounding *(default)* | 1 | 302 (today's whole-unit behavior) |
| Nearest 5 | 5 | 300 |
| Nearest 10 | 10 | 300 |
| Nearest 50 | 50 | 300 |
| Nearest 100 | 100 | 300 |

- Rounding mode is **nearest** (matches existing `Math.round` behavior), not separate up/down.
- **Currency-aware option set:** EUR/USD/GBP-style currencies use `1 / 5 / 10 / 50 / 100`; large-magnitude currencies (e.g. JPY/KRW) use a scaled set (`100 / 500 / 1000 / 5000`). Default to the EUR-style list.

**Behavior**
- **Default = "No rounding" = `factor 1`**, i.e. current behavior; the receive amount is left as it is calculated today.
- **Per-offer only.** The selection lives in the offer view-model/data-model and is **not persisted** to `Preferences`; it resets to `factor 1` each time Create Offer is opened.
- **Maker side only.** No change to the Take Offer screen in this iteration.
- Rounding adjusts the **actual amount** (both the BTC amount and the fiat volume move together), so the rounded figure is what is really transferred — consistent with #1511.
- **Greyed-out, not hidden:** factors that are unreachable for the current amount/price (e.g. would breach the trade limit or fall below the minimum) are **disabled in the menu**, keeping the menu layout stable.
- **HAL Cash:** already forces `factor 10`; the control is overridden/disabled for that payment method.
- **Altcoin/BSQ offers:** control hidden (fiat-only).
- **Min amount:** the same factor is applied to the *Minimum amount* field so range offers stay self-consistent.
- **Range offers:** the maker's chosen factor rounds the offer endpoints; the **taker** re-rounds their chosen amount at `factor 1` on their side. Surface this in the control's tooltip.

## Implementation pointers

The plumbing already exists — this is mostly wiring a `factor` from the UI into the two calculation paths.

- `core/.../util/coin/CoinUtil.java` — `getAdjustedAmount(amount, price, maxTradeLimit, factor)` already accepts the factor (`getRoundedFiatAmount` passes `1`, HalCash passes `10`).
- `core/.../util/VolumeUtil.java` — `getAdjustedFiatVolume(volume, factor)` already accepts the factor.
- `desktop/.../offer/bisq_v1/MutableOfferDataModel.java` — thread the selected factor into `calculateVolumeForAmount()` (~L575) and `calculateAmount()` (~L586), and recalculate when it changes; expose which factors are reachable (for greying-out).
- `desktop/.../offer/bisq_v1/MutableOfferViewModel.java` — hold the per-offer factor + the reachable-factor set as observable state.
- `desktop/.../offer/bisq_v1/MutableOfferView.java` — add the `MenuButton` in the volume `InfoInputTextField` icon slot (next to where `volumeListener` sets the privacy icon, ~L853); fiat-only visibility; HalCash override.
- i18n: new label/tooltip strings in `core/.../i18n/displayStrings.properties` (e.g. `createOffer.roundAmount.*`). Existing `offerbook.info.roundedFiatVolume` stays as-is.

## Out of scope (this iteration)
- Take Offer screen, persisted global default, and any change to the existing privacy popover.
