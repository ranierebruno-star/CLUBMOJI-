# CLUBMOJI Renderer SDK

Biblioteca Android para exibir escudos como símbolos gráficos **inline** dentro de um `TextView` ou `EditText` de um aplicativo que integre explicitamente o SDK. O app anfitrião fornece os arquivos gráficos e precisa ter os direitos de uso correspondentes.

## Estado e compatibilidade

- IDs cadastrados nesta versão: `spfc`, `flamengo`, `palmeiras` e `brasil`.
- O renderizador converte tokens CLUBMOJI em `ReplacementSpan`, mantendo o escudo na linha do texto.
- Isso funciona somente na interface do aplicativo que chama o SDK.
- Não altera WhatsApp, Instagram, ChatGPT, SMS ou outros apps que não integrem o renderizador.
- Os caracteres PUA abaixo **não são emojis Unicode** e podem aparecer como quadrados em apps sem suporte.

## Identificadores estáveis

| ID | Código PUA |
| --- | --- |
| `spfc` | `U+E000` |
| `flamengo` | `U+E001` |
| `palmeiras` | `U+E002` |
| `brasil` | `U+E003` |

O teclado pode inserir os códigos de um caractere. Para mensagens copiáveis ou armazenamento independente de fonte, prefira os tokens textuais ` :clubmoji:spfc: ` (sem os espaços internos).

## Integrar o módulo ao projeto Android

Inclua o módulo SDK no projeto anfitrião e adicione ao `settings.gradle`:

```gradle
include ':clubmoji-sdk'
```

Se o módulo estiver dentro do repositório CLUBMOJI, configure o caminho correspondente:

```gradle
include ':clubmoji-sdk'
project(':clubmoji-sdk').projectDir = file('../CLUBMOJI-/sdk')
```

Na dependência do app:

```gradle
dependencies {
    implementation project(':clubmoji-sdk')
}
```

O módulo requer Android `minSdk 25`. Não há download automático de logotipos, catálogo remoto ou concessão de licenças.

## Renderizar em uma mensagem

Coloque os Drawables licenciados em `res/drawable` do app anfitrião e monte o mapa:

```java
Map<String, Drawable> crests = new HashMap<>();
crests.put("spfc", AppCompatResources.getDrawable(context, R.drawable.crest_spfc));
crests.put("flamengo", AppCompatResources.getDrawable(context, R.drawable.crest_flamengo));

String message = "Vamos! " + ClubmojiEmojiCode.symbolFor("spfc")
        + " contra " + ClubmojiEmojiCode.symbolFor("flamengo");

ClubmojiRenderer.renderInto(messageTextView, message, crests);
```

Para um campo editável, chame após alterações do texto:

```java
editText.addTextChangedListener(new TextWatcher() {
    @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
    @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
    @Override public void afterTextChanged(Editable editable) {
        ClubmojiRenderer.renderEditable(editText, crests);
    }
});
```

O renderizador remove e reaplica apenas os spans CLUBMOJI anteriores, preservando o conteúdo textual e spans de outros tipos. IDs desconhecidos ou sem Drawable correspondente permanecem como texto.

## Protocolo e limitações

Use `ClubmojiEmojiCode.symbolFor("spfc")` para obter o caractere PUA ou `ClubmojiEmojiCode.codePointFor("spfc")` para o inteiro. O SDK também reconhece tokens textuais `:clubmoji:spfc:`.

PUA é uma área privada do Unicode: não tem desenho universal nem associação oficial a clubes. Um app receptor precisa integrar este SDK (ou renderizador equivalente), receber o token e fornecer os ativos correspondentes. O teclado não consegue instalar fontes ou código dentro de apps de terceiros.

O envio Android `commitContent` é outro mecanismo: depende de o app receptor declarar suporte ao MIME e pode ser tratado como conteúdo/anexo, não como emoji inline. Não confunda os dois caminhos.

## Direitos de uso

Escudos, nomes, mascotes e marcas podem estar protegidos por direitos autorais e marcas registradas. O integrador é responsável por obter as autorizações necessárias antes de distribuir ou monetizar os ativos. O SDK não concede qualquer licença.
