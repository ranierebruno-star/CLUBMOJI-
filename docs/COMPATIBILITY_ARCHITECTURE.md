# CLUBMOJI — arquitetura realista de compatibilidade inline

## Requisito principal

O objetivo do produto é que um escudo oficial de clube apareça como parte da linha de texto de uma mensagem, com aparência de emoji, e que o destinatário o veja mesmo sem instalar CLUBMOJI. Uma imagem anexada, figurinha, caractere PUA ou código textual não satisfaz esse requisito.

## Estado da versão Android 0.8.4

A versão 0.8.4 apresenta quatro ativos demonstrativos no painel do teclado (São Paulo FC, Flamengo, Palmeiras e Seleção Brasileira). Antes de tentar enviar, o teclado verifica se o campo receptor declarou suporte a `image/png`; se não declarou, informa que não inseriu anexo nem código. Quando há suporte declarado, prepara o PNG em uma thread de fundo e tenta `commitContent`. Isso reduz o risco de travar a digitação durante o primeiro carregamento, mas não garante renderização inline: o receptor ainda decide como tratar o conteúdo. A compilação, o lint e os testes automatizados da versão 0.8.4 passaram no GitHub Actions. Ainda falta validar em aparelhos físicos e em cada aplicativo receptor; a aprovação da compilação não comprova compatibilidade de ponta a ponta.

## Resultado do teste PUA

O caractere privado U+E000 foi inserido como texto, mas o aplicativo receptor não possui o glifo CLUBMOJI. Por isso aparece como caractere ausente. Não é um erro que possa ser corrigido apenas pelo teclado: fontes privadas não têm desenho universal e cada aplicativo escolhe as fontes que usa.

## Limites técnicos confirmados

1. Um Android IME consegue inserir texto Unicode comum. Não consegue obrigar outro aplicativo a carregar uma fonte, biblioteca ou renderizador arbitrário.
2. A API Android `InputConnection.commitContent` só funciona em cooperação com o aplicativo receptor: o editor declara os tipos MIME aceitos e pode aceitar, ignorar ou tratar o conteúdo como anexo. A API não garante que uma imagem seja desenhada inline na frase.
3. O SDK CLUBMOJI pode renderizar tokens como escudos inline em um app que integre explicitamente o SDK e forneça os arquivos licenciados. Não altera aplicativos que não o integrem.
4. O Unicode Consortium informa que propostas de logotipos, marcas e imagens com direitos de terceiros são recusadas automaticamente. Assim, propor cada escudo oficial como emoji Unicode não é um caminho viável pelas regras atuais.

## Caminhos que permanecem tecnicamente possíveis

- **Integração por parceiros:** aplicativos de mensagens adotam o SDK ou um protocolo comum e renderizam os escudos dentro das mensagens. Isso exige colaboração dos desenvolvedores de cada app e direitos sobre os ativos.
- **Adoção no sistema operacional/fabricante:** um fabricante pode incluir glifos licenciados no próprio conjunto de fontes e teclado do sistema. Isso exigiria acordo comercial e adoção do fabricante; não faria os escudos aparecerem em todos os sistemas e apps automaticamente.
- **Uso no próprio CLUBMOJI:** o app pode oferecer conversas/demonstrações com renderização inline, mas isso não atende ao requisito de aparecer em apps externos sem integração.

## O que não deve ser vendido como solução

- PUA, shortcode ou fonte que só funciona quando o destinatário instala o renderizador.
- PNG/WebP enviado como anexo ou figurinha.
- `commitContent` anunciado como emoji universal.
- APK que apenas compila, sem teste de renderização no aplicativo receptor.

## Critério de liberação

Nenhuma versão será chamada de versão final ou anunciada como cumprindo o requisito principal sem teste real de ponta a ponta: enviar uma mensagem contendo o escudo oficial no app de origem e confirmar que outro aparelho, sem CLUBMOJI instalado, recebe e exibe o escudo inline no corpo da mensagem. O teste deve registrar app, versão, sistema operacional e resultado.

## Fontes técnicas e normativas

- Android Developers — Image keyboard support: https://developer.android.com/develop/ui/views/touch-and-input/image-keyboard
- Android Developers — InputConnection.commitContent: https://developer.android.com/reference/android/view/inputmethod/InputConnection
- Unicode Consortium — Emoji proposal guidelines: https://www.unicode.org/emoji/proposals.html

## Próximas etapas

1. Manter o mecanismo atual apenas como protótipo; o APK 0.8.4 é uma build de teste, não a solução final.
2. Preparar um pacote de integração para parceiros Android com SDK, app de demonstração e protocolo de tokens.
3. Mapear aplicativos de mensagens e fabricantes que poderiam adotar uma integração oficial; obter confirmação técnica e comercial antes de prometer compatibilidade.
4. Obter licenças para os escudos antes de distribuição ou monetização.
5. Só então construir e testar uma versão de produção compatível com os parceiros confirmados.


## Verificação preliminar dos ativos demonstrativos

As páginas do Wikimedia Commons consultadas classificam os arquivos de São Paulo FC, Flamengo e Palmeiras como logotipos de domínio público por limiar de originalidade, mas também os identificam como marcas registradas. A página do escudo da CBF também apresenta classificação de domínio público para o desenho. Essas classificações do Commons não equivalem a autorização comercial, patrocínio, endosso ou licença de marca no Brasil. Portanto, os quatro arquivos continuam sendo apenas demonstrações técnicas; antes de publicar ou monetizar, confirmar diretamente com cada titular os direitos de uso do escudo, nome e eventuais versões atualizadas. Referências consultadas: https://commons.wikimedia.org/wiki/File:São_Paulo_Futebol_Clube_logo_(2022).svg ; https://commons.wikimedia.org/wiki/File:Clube_de_Regatas_do_Flamengo_logo.svg ; https://commons.wikimedia.org/wiki/File:Sociedade_Esportiva_Palmeiras_logo_(1_red_star).svg ; https://commons.wikimedia.org/wiki/File:Brazilian_Football_Confederation_logo.svg .
