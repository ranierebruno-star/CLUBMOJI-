# CLUBMOJI Renderer SDK

This Android library renders explicit CLUBMOJI shortcodes as inline drawable spans in a host app's own TextView. It is an integration component for app developers, not a system-wide font or an Android keyboard trick.

## Add the module

Include the SDK module in the host app's Gradle build, then add `implementation project(':sdk')`.

## Render inline

The host app supplies its own licensed crest Drawables keyed by stable IDs:

```java
Map<String, Drawable> crests = new HashMap<>();
crests.put("spfc", AppCompatResources.getDrawable(context, R.drawable.crest_spfc));
crests.put("flamengo", AppCompatResources.getDrawable(context, R.drawable.crest_flamengo));

ClubmojiRenderer.renderInto(messageTextView,
        "Vamos! :clubmoji:spfc: contra :clubmoji:flamengo:",
        crests);
```

Unknown IDs remain readable as text. The SDK does not download logos or grant rights to use club trademarks.

## Critical compatibility boundary

A host application must deliberately integrate this renderer where it displays message text. The keyboard alone cannot force WhatsApp, Instagram, ChatGPT, SMS apps, or other third-party apps to load this library or replace shortcode/PUA characters with drawings. Those apps remain unchanged unless their developers add support. This SDK is a technical integration path for CLUBMOJI's own app and willing partner apps; it is not universal emoji support.
