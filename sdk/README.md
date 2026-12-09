# CLUBMOJI Renderer SDK

This Android library renders CLUBMOJI symbols inline inside a host app's own TextView/EditText. The host app deliberately integrates the SDK and supplies the crest Drawables it is licensed to display.

## Stable symbol codes

CLUBMOJI reserves these Unicode Private Use Area (PUA) code points as transport identifiers:

| Club ID | Code point |
| --- | --- |
| spfc | U+E000 |
| flamengo | U+E001 |
| palmeiras | U+E002 |
| brasil | U+E003 |

Use `ClubmojiEmojiCode.symbolFor("spfc")` to obtain the one-character transport string, or `codePointFor("spfc")` to obtain its integer code point. The keyboard inserts these one-character codes. The renderer also continues to understand the readable fallback shortcodes such as `:clubmoji:spfc:`.

## Render inline

The host app supplies its own licensed crest Drawables keyed by stable IDs:

```java
Map<String, Drawable> crests = new HashMap<>();
crests.put("spfc", AppCompatResources.getDrawable(context, R.drawable.crest_spfc));
crests.put("flamengo", AppCompatResources.getDrawable(context, R.drawable.crest_flamengo));

String message = "Vamos! " + ClubmojiEmojiCode.symbolFor("spfc")
        + " contra " + ClubmojiEmojiCode.symbolFor("flamengo");

ClubmojiRenderer.renderInto(messageTextView, message, crests);
```

For an editable field, use `ClubmojiRenderer.renderEditable(editText, crests)` after text changes. Unknown codes remain untouched.

## Important compatibility boundary

These assignments use Unicode's Private Use Area. They are not official Unicode emoji, have no universal artwork, and do not make an unmodified app recognize CLUBMOJI. A receiving app must integrate this renderer (or an equivalent CLUBMOJI-aware renderer) and provide the corresponding crest assets. Without that support, a device/app may show an empty box or missing-glyph symbol. The keyboard cannot install code-point artwork into WhatsApp, Instagram, ChatGPT, SMS, or other apps remotely.

The PUA codes are a practical CLUBMOJI protocol for our app and partner integrations; they are not a claim of universal emoji compatibility. The SDK does not download logos or grant rights to use club trademarks.
