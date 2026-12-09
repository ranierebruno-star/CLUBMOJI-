# CLUBMOJI

Teclado Android com identidade visual inspirada no futebol. O aplicativo principal configura o método de entrada; o serviço de teclado é implementado como um Android Input Method Service (IME).

## Estado do projeto — desenvolvimento 0.8.2

- Teclado QWERTY com números opcionais, alternância de símbolos, Shift, apagar e tecla Enter contextual (Enviar, OK, Próximo, Buscar ou Ir).
- Acentos por toque prolongado nas vogais e em C/N.
- Sugestões locais em português, inglês e espanhol, com vocabulário aprendido no próprio aparelho.
- Correções locais básicas em português e espaço automático após pontuação configurável.
- Troca de idioma no botão de globo: Português (Brasil), English (US) e Español; layout espanhol inclui Ñ.
- Painel de emojis por categorias, com inserção direta.
- Painel de futebol e demonstração de quatro identificadores de escudo (São Paulo, Flamengo, Palmeiras e Brasil).
- Área de transferência local com histórico de até 50 itens, com opções de fixar, copiar e excluir.
- Ferramentas de edição: selecionar tudo, copiar, colar, recortar e ocultar teclado.
- Ditado por voz usando o reconhecedor de fala disponível no Android/aparelho.
- Temas visuais disponíveis para os quatro escudos cadastrados; o app não desenha escudos genéricos para clubes sem arte oficial cadastrada.
- Ícone e identificação do aplicativo como CLUBMOJI.

## Limitações conhecidas — ainda não é uma versão de produção

- O painel de futebol ainda usa símbolos Unicode; não há catálogo de escudos oficiais, mascotes ou figurinhas licenciadas.
- Deslizar para digitar, tradução integrada, reescrita/IA, correção gramatical avançada, sincronização de conta, serviços premium e suporte remoto não estão implementados.
- As sugestões e correções atuais são locais e básicas; não equivalem aos motores linguísticos de teclados comerciais.
- A demonstração no app principal renderiza os quatro escudos como símbolos gráficos inline dentro do campo de texto de teste. O carregamento atual dos arquivos depende de conexão de internet na primeira utilização.
- O ditado depende de um serviço de reconhecimento de voz instalado e disponível no aparelho.
- A compilação de CI confirma apenas que o APK compila. Ainda faltam testes em aparelhos físicos, validação visual dos arquivos em diferentes telas e testes de compatibilidade em cada app de destino.

## Construção

O projeto usa Android Gradle Plugin e compila com Gradle 8.13 e JDK 17.

```bash
gradle assembleDebug
```

APK de desenvolvimento é gerado em `app/build/outputs/apk/debug/`.

## Identificação

- Application ID: `br.com.clubmoji`
- Versão de desenvolvimento: `0.8.2`
- Min SDK: 25
- Target SDK: 35

## Direitos de uso

Escudos, marcas, mascotes e imagens de clubes, seleções e competições devem ser adicionados somente após avaliação de direitos autorais, marcas e permissões de uso aplicáveis.

## Renderização inline — nova arquitetura em desenvolvimento

O projeto inclui o módulo `sdk/` com o CLUBMOJI Renderer. O app principal já usa esse renderizador em sua própria demonstração: ao inserir mais de um escudo, os símbolos permanecem inline na frase. Apps Android parceiros podem fazer o mesmo ao integrar explicitamente o SDK e fornecer seus próprios arquivos licenciados. Consulte [sdk/README.md](sdk/README.md) e [docs/COMPATIBILITY_ARCHITECTURE.md](docs/COMPATIBILITY_ARCHITECTURE.md).

**Limite importante:** isso não ativa escudos dentro de WhatsApp, Instagram, ChatGPT ou outros apps automaticamente. Cada app precisa integrar o SDK. O teclado Android não pode obrigar apps de terceiros a carregar fontes ou renderizadores externos. O caractere PUA testado anteriormente não é um emoji universal.
