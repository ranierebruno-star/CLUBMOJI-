# CLUBMOJI

Teclado Android com identidade visual inspirada no futebol. O aplicativo principal configura o método de entrada; o serviço de teclado é implementado como um Android Input Method Service (IME).

## Estado do projeto — desenvolvimento 0.8.4

- Teclado QWERTY com números opcionais, alternância de símbolos, Shift, apagar e tecla Enter contextual (Enviar, OK, Próximo, Buscar ou Ir).
- Acentos por toque prolongado nas vogais e em C/N.
- Sugestões locais em português, inglês e espanhol, com vocabulário aprendido no próprio aparelho.
- Correções locais básicas em português e espaço automático após pontuação configurável.
- Troca de idioma no botão de globo: Português (Brasil), English (US) e Español; layout espanhol inclui Ñ.
- Painel de emojis por categorias, com inserção direta.
- Painel de futebol com catálogo demonstrativo em grade, exibindo os quatro escudos cadastrados (São Paulo, Flamengo, Palmeiras e Brasil).
- Área de transferência local com histórico de até 50 itens, com opções de fixar, copiar e excluir.
- Ferramentas de edição: selecionar tudo, copiar, colar, recortar e ocultar teclado.
- Ditado por voz usando o reconhecedor de fala disponível no Android/aparelho.
- Temas visuais disponíveis para os quatro escudos cadastrados; o app não desenha escudos genéricos para clubes sem arte oficial cadastrada.
- Ícone e identificação do aplicativo como CLUBMOJI.

## Limitações conhecidas — ainda não é uma versão de produção

- O painel de futebol ainda não possui catálogo completo de escudos oficiais ou mascotes licenciados.
- A demonstração no app principal renderiza quatro escudos como símbolos gráficos inline apenas dentro do próprio CLUBMOJI.
- O SDK permite que um aplicativo parceiro renderize escudos inline, mas esse aplicativo precisa integrar o SDK e fornecer ativos licenciados.
- O teclado Android não consegue instalar fontes, código ou renderizadores dentro de WhatsApp, Instagram, ChatGPT, SMS ou outros aplicativos de terceiros.
- A API Android `commitContent` envia conteúdo avançado somente quando o app receptor declara suporte ao tipo MIME. O receptor pode tratar esse conteúdo como anexo, não como caractere emoji inline.
- Caracteres Unicode da área privada (PUA) não são emojis universais: sem um renderizador instalado no app receptor, podem aparecer como quadrados ou caracteres ausentes.
- O Unicode Consortium informa que propostas de logotipos, marcas e imagens protegidas por direitos de terceiros são recusadas automaticamente. Portanto, cadastrar os escudos oficiais dos clubes como emojis Unicode não é um caminho disponível pelas regras atuais.
- Consequentemente, ainda não existe uma versão que cumpra o requisito de mostrar os escudos oficiais como emojis nativos em qualquer aplicativo, inclusive para destinatários sem CLUBMOJI. Nenhum APK deve ser anunciado como cumprindo esse requisito até que exista uma solução interoperável real e testada.
- Deslizar para digitar, tradução integrada, reescrita/IA, correção gramatical avançada, sincronização de conta, serviços premium e suporte remoto não estão implementados.
- As sugestões e correções atuais são locais e básicas; não equivalem aos motores linguísticos de teclados comerciais.
- O carregamento atual dos arquivos de demonstração depende de conexão de internet na primeira utilização.
- O ditado depende de um serviço de reconhecimento de voz instalado e disponível no aparelho.
- A compilação de CI confirma que o APK compila e passa lint/testes automatizados. Ainda faltam testes em aparelhos físicos e validação de compatibilidade em cada app de destino.

## Construção

O projeto usa Android Gradle Plugin e compila com Gradle 8.13 e JDK 17.

```bash
gradle assembleDebug
```

APK de desenvolvimento é gerado em `app/build/outputs/apk/debug/`.

## Identificação

- Application ID: `br.com.clubmoji`
- Versão de desenvolvimento: `0.8.4`
- Min SDK: 25
- Target SDK: 35

## Direitos de uso

Escudos, marcas, mascotes e imagens de clubes, seleções e competições devem ser adicionados somente após avaliação de direitos autorais, marcas e permissões de uso aplicáveis.

## Renderização inline para parceiros

O projeto inclui o módulo `sdk/` com o CLUBMOJI Renderer. Apps Android parceiros podem integrar explicitamente o SDK e fornecer seus próprios arquivos licenciados. Consulte [sdk/README.md](sdk/README.md) e [docs/COMPATIBILITY_ARCHITECTURE.md](docs/COMPATIBILITY_ARCHITECTURE.md).

**Limite importante:** isso não ativa escudos dentro de apps de terceiros automaticamente. Cada app precisa integrar o SDK. O caractere PUA testado anteriormente não é um emoji universal.
