# Assinatura do APK: passo a passo

O Android só instala uma versão nova do app por cima da anterior se as duas tiverem a mesma
"assinatura" (uma chave digital). Sem isso, para atualizar seria preciso desinstalar o app, e
as músicas seriam apagadas. Este passo a passo é feito **uma vez só**, de preferência num
computador (copiar textos longos é mais fácil que no tablet).

## Parte 0: deixar a main como branch padrão (1 minuto, só se ainda não fez)

O GitHub só mostra em **Actions** os botões que estão na branch padrão. Se a padrão não for a
**main**, o item "Gerar chave de assinatura" não aparece.

1. Abra https://github.com/Augusto528/app-cifras/settings (aba **Settings** do repositório).
2. Em **General**, procure **Default branch**. Se aparecer outra branch (por exemplo, `probe`),
   clique no ícone de duas setas ao lado, escolha **main**, clique em **Update** e confirme.
3. (Opcional) Em https://github.com/Augusto528/app-cifras/branches, apague as branches
   `probe` e `proxima-versao` pelo ícone de lixeira. Elas não são mais usadas.

## Parte 1: gerar a chave (2 minutos)

1. Abra https://github.com/Augusto528/app-cifras e entre na sua conta do GitHub.
2. Clique na aba **Actions** (no topo, entre "Pull requests" e "Projects").
3. Na coluna da esquerda, clique em **Gerar chave de assinatura**.
4. À direita aparece uma faixa azul clara com o botão **Run workflow**. Clique nele.
5. No campo "Digite SIM para gerar uma chave nova", escreva `SIM` (maiúsculas) e clique no
   botão verde **Run workflow**.
6. Espere cerca de 1 minuto e recarregue a página. A execução aparece com um ✅ verde.
7. Clique no nome da execução. Lá embaixo, em **Artifacts**, clique em
   **chave-de-assinatura** para baixar um arquivo `.zip`.
8. Abra (descompacte) o `.zip`. Dentro há:
   - `1-KEYSTORE_BASE64.txt`
   - `2-KEYSTORE_PASSWORD.txt`
   - `3-KEY_ALIAS.txt`
   - `release-guarde-em-local-seguro.jks`
   - `LEIA-ME.txt`

> O arquivo fica disponível para download por apenas 1 dia. Se passar do prazo, é só repetir a
> Parte 1 (antes de fazer a Parte 2).

## Parte 2: guardar os três segredos no repositório (5 minutos)

9. Volte para https://github.com/Augusto528/app-cifras e clique na aba **Settings**
   (a última à direita, com ícone de engrenagem).
10. Na coluna da esquerda, procure a seção **Security**, clique em
    **Secrets and variables** e depois em **Actions**.
11. Clique no botão verde **New repository secret**.
12. Primeiro segredo:
    - Em **Name**, escreva exatamente: `KEYSTORE_BASE64`
    - Abra o arquivo `1-KEYSTORE_BASE64.txt` (Bloco de Notas, por exemplo), selecione tudo
      (Ctrl+A), copie (Ctrl+C) e cole em **Secret** (Ctrl+V). É um texto longo, de uma linha só.
    - Clique em **Add secret**.
13. Clique de novo em **New repository secret**. Segundo segredo:
    - **Name**: `KEYSTORE_PASSWORD`
    - **Secret**: todo o conteúdo de `2-KEYSTORE_PASSWORD.txt`
    - Clique em **Add secret**.
14. Clique de novo em **New repository secret**. Terceiro segredo:
    - **Name**: `KEY_ALIAS`
    - **Secret**: o conteúdo de `3-KEY_ALIAS.txt` (é a palavra `cifras`)
    - Clique em **Add secret**.
15. Confira: a lista "Repository secrets" deve mostrar os três nomes,
    `KEY_ALIAS`, `KEYSTORE_BASE64` e `KEYSTORE_PASSWORD`.

## Parte 3: guardar uma cópia e avisar

16. Guarde o `.zip` inteiro num lugar seguro e particular (por exemplo, uma pasta no seu Google
    Drive chamada "Chave do app de cifras"). Não compartilhe com ninguém.
17. Apague o `.zip` e a pasta descompactada da pasta Downloads.
18. Me avise no projeto que terminou. A partir do próximo build, o APK sai com a chave fixa.

## Depois disso, no tablet

19. Na **primeira** vez depois de configurar a chave, desinstale a versão antiga do app
    (ela foi assinada com uma chave temporária) e instale a nova. Se já tiver músicas
    cadastradas, faça antes um backup (disponível a partir da Etapa 6) ou me avise.
20. Dali em diante, cada versão nova instala por cima, sem perder nada.

## Se algo der errado

- **O build falhou depois de criar os segredos:** confira se os nomes estão escritos
  exatamente como acima, em maiúsculas, e se não sobrou espaço ou linha em branco no valor.
  Para corrigir, clique no lápis ao lado do segredo e cole o valor de novo.
- **Não sei se já fiz isso:** veja a Parte 2, item 15. Se os três nomes aparecem, está feito.
- **Nunca rode "Gerar chave de assinatura" de novo depois que o app estiver em uso**, a menos
  que eu peça: uma chave nova obriga a desinstalar o app.
