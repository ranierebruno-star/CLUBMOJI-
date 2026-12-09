# CLUBMOJI — especificação do protótipo de glifos

## Objetivo do produto

O CLUBMOJI pretende oferecer escudos de clubes como símbolos compactos, escolhidos na aba de futebol do teclado e inseridos no fluxo do texto. O resultado desejado é um caractere visual único, não uma sequência de círculos e letras, nem uma figurinha ou anexo.

## O que a plataforma permite hoje

O teclado Android pode inserir texto por `InputConnection.commitText()`. Esse caminho entrega caracteres Unicode ao aplicativo de destino, mas a aparência de cada caractere depende da fonte disponível no destino.

O Android também oferece `InputConnection.commitContent()` para conteúdo rico, como PNG. Isso depende de cooperação do aplicativo de destino e pode resultar em conteúdo de imagem/anexo, portanto não satisfaz sozinho o requisito de emoji textual universal.

## Experimento de glifo próprio

Será reservado um intervalo privado para testes, sem alegar que esses pontos são emojis oficiais:

| Código de teste | Símbolo CLUBMOJI |
| --- | --- |
| U+E000 | Escudo São Paulo |
| U+E001 | Escudo Flamengo |
| U+E002 | Escudo Palmeiras |
| U+E003 | Emblema Brasil |

A fonte CLUBMOJI deverá conter os desenhos vetoriais correspondentes. O teclado poderá carregar essa fonte dentro do próprio aplicativo para exibir os glifos no seletor.

## Limite de interoperabilidade

Um caractere da Private Use Area não tem significado visual universal. O aplicativo que recebe o texto precisa ter uma fonte que contenha o mesmo glifo e concordar com o mesmo mapeamento. Sem isso, o receptor pode mostrar um quadrado vazio, um símbolo ausente ou outro desenho. Instalar a fonte apenas dentro do CLUBMOJI não instala essa fonte em WhatsApp, Instagram, ChatGPT ou outros aplicativos.

Por isso, o teste de inserção PUA só será considerado aprovado se o glifo for visível também no aplicativo receptor. Não será anunciado como emoji universal antes dessa validação.

## Critérios do protótipo

1. Desenhar cada escudo como glifo vetorial limpo, reconhecível em tamanho de emoji.
2. Exibir o glifo no seletor do teclado sem abrir galeria, navegador ou visualizador.
3. Inserir um único ponto de código PUA por toque, sem anexar imagem.
4. Testar o mesmo caractere no campo de texto do CLUBMOJI e em aplicativos externos.
5. Registrar por aplicativo: glifo correto, quadrado vazio, texto removido ou conteúdo convertido.
6. Manter uma alternativa de compatibilidade claramente identificada caso o receptor não tenha a fonte.

## Critério de produto

A versão só poderá ser descrita como “emoji de escudo em qualquer conversa” quando o mesmo símbolo aparecer corretamente, em tamanho de caractere, nos aplicativos externos testados sem anexar uma imagem. Caso a fonte precise ser instalada separadamente em cada aplicativo, isso será informado como limitação, não como compatibilidade universal.

## Direitos e distribuição

O uso comercial de escudos, nomes, mascotes e marcas oficiais requer avaliação de licenciamento com os respectivos titulares. O protótipo técnico não concede esses direitos.
