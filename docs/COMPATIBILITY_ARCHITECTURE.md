# CLUBMOJI — arquitetura realista de compatibilidade inline

## Resultado do teste PUA

O caractere privado U+E000 foi inserido como texto, mas o aplicativo receptor não possui o glifo CLUBMOJI. Por isso aparece como caractere ausente. Não é um erro que possa ser corrigido apenas pelo teclado: fontes privadas não têm desenho padronizado e cada aplicativo escolhe as fontes que usa.

## Nova arquitetura

1. O teclado mantém um identificador estável para cada escudo; não anuncia pontos PUA como emojis universais.
2. Aplicativos que adotarem o CLUBMOJI Renderer SDK poderão transformar tokens `:clubmoji:spfc:` em imagens vetoriais/Drawables inline usando ReplacementSpan.
3. O aplicativo anfitrião fornece os ativos de escudos licenciados e chama o renderizador ao exibir o texto.
4. Aplicativos sem integração não recebem desenho inline. O Android IME não tem permissão para injetar uma fonte, código ou biblioteca dentro de WhatsApp, Instagram, ChatGPT ou qualquer outro app.

## O que isso resolve e o que não resolve

O SDK fornece um mecanismo concreto para um app compatível exibir o escudo dentro da linha de texto, alinhado à altura da fonte, sem transformar o símbolo em anexo. Ele permite que o próprio CLUBMOJI e parceiros implementem mensagens com escudos inline.

Ele NÃO faz escudos aparecerem em aplicativos que não adotarem o SDK. Não existe API pública de teclado Android que obrigue apps de terceiros a desenhar um glifo arbitrário dentro de texto comum. Enviar PNG por commitContent depende do app receptor e pode virar anexo, portanto não é tratado como solução equivalente.

## Próximas etapas técnicas

- Integrar o SDK no app CLUBMOJI e criar uma tela de conversa de demonstração que renderize tokens como escudos inline.
- Ajustar o teclado para oferecer inserção de tokens legíveis apenas em contextos que suportem CLUBMOJI; em apps sem suporte, informar a limitação em vez de inserir caracteres PUA invisíveis.
- Preparar documentação e amostra para parceiros Android.
- Validar renderização, escala, acessibilidade e cópia/compartilhamento.
- Obter licenças e autorizações antes de distribuir ativos oficiais comercialmente.

## Critério de comunicação

Só chamar de compatível com um aplicativo depois de testar nele a renderização inline real. Não usar “emoji universal”, “funciona em qualquer conversa” ou “compatível com WhatsApp/Instagram” sem integração e teste documentados.
