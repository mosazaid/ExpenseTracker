# ADR-011: Item prices come from receipts or by hand, not from splits

**Status:** Accepted
**Date:** 2026-12-22
**Feature:** price-memory

## Context
Price memory recorded every split item's amount as its unit price. A split holds the line total (2.02 kg of chicken for 5.050), so the history compared totals with prices per kilo and showed false changes. Receipts print price, quantity and total per line. The user asked to stop using splits, to read the receipt photo, to see the items on a new screen and tick what to keep, and to keep entering prices by hand.

## Decision
- Splits no longer write to price memory, and the after-save note no longer compares split amounts with it.
- Google ML Kit text recognition (bundled model) reads the photo on the device. It does not read Arabic, so it is used for numbers, item codes and Latin text. Each line shows its strip of the photo.
- Names it cannot read go to `ArabicNameReader`: PaddleOCR's `arabic_PP-OCRv5_mobile_rec` model (Apache 2.0, 8 MB, `assets/receipt/`) run by ONNX Runtime 1.22.0 on the device. The text is a draft: the user corrects it, and the correction is remembered by item code. Numbers inside Arabic names are often misread (700 came out as ٦٥٥); prices never come from this model. Printed names are filled in only when most of the receipt's names are readable. Short shop codes are remembered per tax number, barcodes everywhere.
- `ReceiptParser` finds item lines by arithmetic, not by layout: neighbouring numbers where price x quantity = total. This works for different column orders and for two receipts in one photo. Lines that cannot be checked are marked and start unticked. A price read without its decimal point (0300) counts only when the sum confirms it.
- Nothing is saved without the review screen (`ReceiptPrices`). It opens from the Add form (a tick box after attaching a photo), an expense's details, and Price memory.
- Saving keeps one price per item, shop and day, so reading a receipt twice adds no copies. A price without a shop counts as the same shop. Names match by `ItemNameKey`, which ignores case, spaces and common Arabic spelling variants.
- The app stays offline: the INTERNET permission and the usage upload service that ML Kit adds are removed in the manifest.
- No Room change. Names by code live in the DataStore file `receipt_memory`.

## Alternatives considered
| Alternative | Why not |
|---|---|
| Add a quantity to split items | The user finds splits inaccurate for prices; it needs a schema change |
| Tesseract with Arabic data | Not tried; the PaddleOCR model gave usable names on the real receipt |
| Cloud reading | Sends receipts out of an app that is offline today |

## Consequences
- First receipt from a shop needs its names checked; later ones fill in the corrected names.
- The app grows by about 26 MB per phone (model and native library); an APK for all processors grows by about 81 MB.
- Prices recorded from splits before this stay until the user deletes them, one by one or with "Delete all prices".
- Receipts whose text is not a table of numbers are not read; the user adds those items by hand.
