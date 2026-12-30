# Sincronização pelo Google Drive: passo a passo

O Google só deixa um app usar o Drive depois que ele é cadastrado. O cadastro é gratuito, feito
**uma vez só** (cerca de 10 minutos, melhor num computador) e vale para todos os seus aparelhos.
Os nomes dos botões podem mudar um pouco, porque o Google altera essas páginas de vez em quando.

## Parte 1: cadastrar o app no Google

Use a **mesma conta do Google** que está no tablet e no celular.

1. Abra https://console.cloud.google.com/projectcreate, dê o nome `Cifras` e clique em **Criar**.
   Confira no topo da página se o projeto `Cifras` está selecionado.
2. Abra https://console.cloud.google.com/apis/library/drive.googleapis.com e clique em **Ativar**.
3. Abra https://console.cloud.google.com/auth/overview e clique em **Vamos começar** (Get started):
   - Nome do app: `Cifras`. E-mail de suporte: o seu.
   - Público-alvo: **Pessoal** (Personal), se aparecer. Senão, **Externo** (External).
   - E-mail de contato: o seu. Aceite os termos e clique em **Criar**.
4. Só se escolheu **Externo**: abra https://console.cloud.google.com/auth/audience e clique em
   **Publicar app**. Sem isso, a autorização vence a cada 7 dias.
5. Abra https://console.cloud.google.com/auth/clients/create e preencha:
   - Tipo de aplicativo: **Android**
   - Nome: `Cifras`
   - Nome do pacote: `com.augusto.cifras`
   - Impressão digital SHA-1: `37:BE:C6:7E:B4:47:E5:0E:0F:4F:0E:48:DE:11:6A:BF:08:93:F7:AF`
6. Clique em **Criar**. Não precisa copiar nem baixar nada. Pode levar alguns minutos para valer.

A SHA-1 é da chave de assinatura do app (ver [assinatura.md](assinatura.md)). Se a chave for trocada,
cadastre a nova do mesmo jeito.

## Parte 2: ligar nos aparelhos

1. Comece pelo **tablet**: Configurações → Sincronização → **Conectar ao Google Drive**, escolha a
   conta e autorize. Deixe o app aberto no Wi-Fi até aparecer "Última sincronização".
2. Faça o mesmo no **celular**, com a mesma conta.

## Como funciona

- Com o app aberto, sincroniza ao abrir, segundos depois de cada mudança, a cada minuto e ao sair.
  Com o app fechado, nada acontece; as mudanças chegam quando ele for aberto.
- Sem internet tudo continua funcionando. As mudanças se juntam na próxima vez.
- Se os dois aparelhos mudarem coisas diferentes da mesma música (letra num, tom no outro), ficam as
  duas. Se mudarem a mesma coisa, vale a mais recente; a cifra trocada fica no histórico da música.
- Num repertório, a lista de itens conta como uma coisa só: se os dois mudarem a lista sem internet,
  vale a mais recente.
- Excluir num aparelho exclui no outro. Editar depois da exclusão traz o item de volta.
- Os PDFs das partituras só passam no Wi-Fi, ou ao tocar em "Sincronizar agora".
- Gravações de ensaio passam pelo Wi-Fi, como os PDFs. Apagar uma num aparelho apaga no outro.
- **Não** sincronizam: áudios ligados às músicas, histórico de edições,
  preferências e cores do app.
- Os arquivos ficam numa área reservada do app no seu Drive. O app não consegue ver nem mudar os seus
  outros arquivos.
- "Desconectar" só para de sincronizar. Nada é apagado.

## Por dentro

Cada aparelho grava só o próprio arquivo (`aparelho-<id>.json.gz`), com cada item no formato do
[backup](backup-format.md) e a hora em que cada campo mudou, e lê os dos outros. Assim, dois aparelhos
ao mesmo tempo não apagam o que o outro gravou. Os PDFs ficam em `score-<id>.pdf`; os de partituras
excluídas saem do Drive depois de 30 dias.
