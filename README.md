# CLUBMOJI

Teclado Android com identidade visual inspirada no futebol. O aplicativo principal configura o método de entrada; o serviço de teclado é implementado como um Android Input Method Service (IME).

## Recursos implementados na linha 0.5.1

- Teclado QWERTY com números opcionais, alternância de símbolos, Shift, apagar e tecla Enter contextual (Enviar, OK, Próximo, Buscar ou Ir).
- Acentos por toque prolongado nas vogais e em C/N.
- Sugestões locais em português, inglês e espanhol, com vocabulário aprendido no próprio aparelho.
- Correções locais básicas em português e espaço automático após pontuação configurável.
- Troca de idioma no botão de globo: Português (Brasil), English (US) e Español; layout espanhol inclui Ñ.
- Painel de emojis por categorias, com inserção direta.
- Painel de futebol com símbolos Unicode temáticos.
- Área de transferência local com histórico limitado a oito itens.
- Ferramentas de edição: selecionar tudo, copiar, colar, recortar e ocultar teclado.
- Ditado por voz usando o reconhecedor de fala disponível no Android/aparelho.
- Personalização de tema, altura, vibração, som, linha numérica e modo de uma mão.
- Ícone e identificação do aplicativo como CLUBMOJI.

## Limitações conhecidas — ainda não é uma versão de produção

- O painel de futebol ainda usa símbolos Unicode; não há catálogo de escudos oficiais, mascotes ou figurinhas licenciadas.
- Deslizar para digitar, tradução integrada, reescrita/IA, correção gramatical avançada, sincronização de conta, serviços premium e suporte remoto não estão implementados.
- As sugestões e correções atuais são locais e básicas; não equivalem aos motores linguísticos de teclados comerciais.
- Inserção de imagens inline depende do suporte do aplicativo de destino ao protocolo de conteúdo do Android. Muitos aplicativos aceitam apenas texto ou compartilham imagens como anexos.
- O ditado depende de um serviço de reconhecimento de voz instalado e disponível no aparelho.
- A compilação de CI confirma que o APK compila; testes em aparelhos físicos e compatibilidade por aplicativo de destino ainda são necessários.

## Construção

O projeto usa Android Gradle Plugin e compila com Gradle 8.13 e JDK 17.

```bash
gradle assembleDebug
```

APK de desenvolvimento é gerado em `app/build/outputs/apk/debug/`.

## Identificação

- Application ID: `br.com.clubmoji`
- Versão de desenvolvimento: `0.5.1`
- Min SDK: 25
- Target SDK: 35

## Direitos de uso

Escudos, marcas, mascotes e imagens de clubes, seleções e competições devem ser adicionados somente após avaliação de direitos autorais, marcas e permissões de uso aplicáveis.

## Renderização inline — nova arquitetura em desenvolvimento

O projeto agora inclui o módulo `sdk/` com o CLUBMOJI Renderer. Apps Android que integrem explicitamente o SDK podem transformar tokens como `:clubmoji:spfc:` em escudos inline dentro de seus próprios TextViews, usando ReplacementSpan. Consulte [sdk/README.md](sdk/README.md) e [docs/COMPATIBILITY_ARCHITECTURE.md](docs/COMPATIBILITY_ARCHITECTURE.md).

**Limite importante:** isso não ativa escudos dentro de WhatsApp, Instagram, ChatGPT ou outros apps automaticamente. Cada app precisa integrar o SDK. O teclado Android não pode obrigar apps de terceiros a carregar fontes ou renderizadores externos. O caractere PUA testado anteriormente não é um emoji universal.
