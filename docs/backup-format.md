# Formato do arquivo de backup

O backup é um arquivo **.zip** criado em **Configurações → Backup e restauração → Fazer backup**.
Dentro dele ficam:

- `backup.json`: todas as músicas (com a cifra estruturada), os repertórios e os dados das
  partituras, no formato descrito abaixo (JSON, UTF-8);
- `scores/<id>.pdf`: o PDF de cada partitura.

Backups antigos, que eram só o arquivo `.json`, continuam podendo ser restaurados.

## Estrutura

```json
{
  "format": "cifras-backup",
  "formatVersion": 1,
  "exportedAt": 1765411200000,
  "appVersion": "0.1.10",
  "songs": [ ... ],
  "setlists": [ ... ],
  "scores": [ ... ]
}
```

| Campo | Tipo | Descrição |
|---|---|---|
| `format` | texto | Sempre `cifras-backup`. Arquivos com outro valor são recusados. |
| `formatVersion` | número | Versão deste formato. Hoje é `1`. O app recusa versões mais novas que ele conhece. |
| `exportedAt` | número | Data do backup, em milissegundos desde 1970 (UTC). |
| `appVersion` | texto ou nulo | Versão do app que gerou o arquivo. |
| `songs` | lista | Músicas (ver abaixo). |
| `setlists` | lista | Repertórios (ver abaixo). |
| `scores` | lista | Partituras em PDF (ver abaixo). Ausente em backups antigos. |
| `folders` | lista | Pastas e subpastas (ver abaixo). Ausente em backups antigos. |

### Música (`songs[]`)

| Campo | Tipo | Descrição |
|---|---|---|
| `id` | texto | Identificador único (UUID). |
| `title` | texto | Título. |
| `artist` | texto | Artista (pode ser vazio). |
| `originalKey` | texto ou nulo | Tom original, como `G`, `F#` ou `Am`. |
| `tuning` | texto ou nulo | Afinação; nulo significa padrão. |
| `capo` | número | Casa do capotraste (0 = sem capotraste). |
| `content` | objeto | Cifra estruturada (ver abaixo). |
| `createdAt`, `updatedAt` | número | Datas de criação e última edição, em milissegundos. |
| `isFavorite` | booleano | Se está nos favoritos. |
| `transposeSteps` | número | Transposição escolhida, em semitons (-6 a +6). |
| `scrollSpeed` | número ou nulo | Velocidade de rolagem da música (1 a 20); nulo usa o padrão. |
| `notes` | texto | Anotações de texto da música. |
| `ink` | objeto | Anotações à mão (S Pen), por número de colunas (ver "Anotações à mão"). |
| `bpm` | número ou nulo | Andamento, para o metrônomo. |
| `durationSeconds` | número ou nulo | Duração da música, para a rolagem automática. |
| `playCapo` | número ou nulo | Capotraste que você usa ao tocar (nulo = o da cifra). |
| `folderIds` | lista de texto | Pastas onde a música está (ids de `folders`). Uma música pode estar em várias pastas e continua na biblioteca. Backups antigos podem ter `folderId` (uma pasta só), que também é lido. |
| `listenUrl` | texto ou nulo | Link do botão "Ouvir" (por exemplo, YouTube). |
| `playCount`, `lastPlayedAt` | número | Quantas vezes a música foi aberta para tocar e quando (para "Mais tocadas"). |
| `versionGroup` | texto ou nulo | Nas versões extras de uma música: o id da versão principal. Nulo na principal. |
| `versionName` | texto ou nulo | Nome da versão ("Acústica", "Meu arranjo"). |
| `studyStatus` | texto ou nulo | Situação de estudo: `LEARNING`, `REHEARSING` ou `READY`. Nulo = sem situação. |

### Cifra estruturada (`content`)

```json
{
  "version": 1,
  "sections": [
    {
      "type": "CHORUS",
      "label": "Refrão",
      "lines": [
        { "kind": "chords", "segments": [
            { "chord": "G7M", "lyric": "O pato vinha " },
            { "chord": "E7(9)", "lyric": "cantando" }
        ] },
        { "kind": "tab", "text": "E|---3---|" },
        { "kind": "comment", "text": "(2x)" }
      ]
    }
  ]
}
```

- `type` da seção: `INTRO`, `VERSE`, `PRE_CHORUS`, `CHORUS`, `BRIDGE`, `SOLO`, `INTERLUDE`,
  `OUTRO`, `NOTE` ou `OTHER`. `label` é o nome como aparece na cifra.
- Linhas `chords`: cada segmento é um acorde (`chord`, pode ser nulo no início da linha) e o trecho
  da letra que começa nele (`lyric`). Linha sem segmentos = linha em branco.
- Linhas `tab` (tablatura) e `comment` (observação) guardam o texto como está.

### Repertório (`setlists[]`)

| Campo | Tipo | Descrição |
|---|---|---|
| `id` | texto | Identificador único. |
| `name` | texto | Nome do repertório. |
| `createdAt`, `updatedAt` | número | Datas em milissegundos. |
| `songIds` | lista de texto | Só as músicas, na ordem do repertório (ids de `songs`). Mantido para versões antigas do app. |
| `items` | lista de texto | Todos os itens na ordem: `song:<id>` (cifra), `score:<id>` (partitura) ou `sep:<título>` (separador, como "Louvor"). Quando vazio, vale `songIds`. |
| `itemKeys` | lista | Na mesma ordem de `items`: `null` ou `{ "transposeSteps", "playCapo", "note", "color", "collapsed" }` com o tom, o capo e a nota só deste repertório, a cor do separador e as partes da música recolhidas (números das seções, a partir de 0). |
| `eventDate` | número ou nulo | Dia do evento, em dias desde 1970-01-01 (nulo = sem data). |
| `rehearsals` | lista | Ensaios deste repertório: `{ "id", "day", "title" }` (`day` em dias desde 1970-01-01; `title` é a observação). |

### Ensaio avulso (`rehearsals[]`)

Ensaios do calendário que não são de nenhum repertório: `{ "id", "day", "title" }`, como acima.

### Partitura (`scores[]`)

| Campo | Tipo | Descrição |
|---|---|---|
| `id` | texto | Identificador único (UUID). O PDF fica em `scores/<id>.pdf` dentro do .zip. |
| `title` | texto | Título. |
| `artist` | texto | Compositor ou artista (pode ser vazio). |
| `pageCount` | número | Número de páginas do PDF. |
| `createdAt`, `updatedAt` | número | Datas em milissegundos. |
| `ink` | objeto | Anotações à mão por página: a chave é o número da página a partir de 0. As coordenadas ficam em 1/40 da largura da página. O PDF em si não é alterado. |
| `cropMargins` | sim/não | Mostrar a partitura sem as margens brancas. |
| `pageOrder` | lista de números | Páginas (a partir de 0) na ordem em que são tocadas, com repetições. Vazia = a ordem do PDF. |
| `markers` | lista de `{label, page}` | Marcadores para pular a uma página (a partir de 0). |
| `playCount`, `lastPlayedAt` | número | Quantas vezes foi aberta para tocar e quando. |
| `isFavorite` | sim/não | Se está nas favoritas (falta em backups antigos: não favorita). |
| `folderIds` | lista de texto | Pastas onde a partitura está (aceita também `folderId`, de backups antigos). |

### Pasta (`folders[]`)

| Campo | Tipo | Descrição |
|---|---|---|
| `id` | texto | Identificador único (UUID). |
| `name` | texto | Nome da pasta. |
| `parentId` | texto ou nulo | Pasta de cima; nulo = pasta do início. Uma pasta de cima que não existe faz a pasta ir para o início. |
| `createdAt` | número | Data de criação em milissegundos. |
| `color` | número ou nulo | Cor da pasta (ARGB). |
| `position` | número | Ordem escolhida à mão entre as pastas irmãs (0 = por nome). |

### Anotações à mão (`ink`)

```json
{ "layouts": { "1": [ { "color": 4291767087, "width": 0.12, "points": [1.0, 2.0, 3.5, 2.2], "highlighter": false } ] } }
```

Cada traço tem a cor (ARGB), a espessura e os pontos `x, y` intercalados. Nas músicas, a chave
de `layouts` é o número de colunas e a unidade é o tamanho da fonte; nas partituras, a chave é a
página.

## Restauração e duplicatas

Ao restaurar, o app compara cada música do arquivo com a biblioteca, pelo `id` ou pelo mesmo
título e artista (sem diferenciar acentos e maiúsculas):

- **Nova:** é adicionada.
- **Idêntica** (mesmo título, artista e cifra): é ignorada, sem duplicar.
- **Outra versão da mesma música:** você escolhe, para todas de uma vez, entre manter as da
  biblioteca, substituir pelas do backup (com confirmação) ou manter as duas.

Repertórios do arquivo são recriados apontando para as músicas certas, mesmo quando uma música
foi mantida, substituída ou duplicada. Tudo é gravado numa única transação: se algo falhar,
nada é alterado.

## Repertório compartilhado

"Compartilhar" num repertório gera um .zip neste mesmo formato, só com aquele repertório, as cifras
e as partituras dele (sem pastas; cada cifra vai como versão principal). No outro aparelho, o botão
de importar da tela de repertórios (ou "Restaurar backup") lê o arquivo e junta à biblioteca, com as
mesmas opções para músicas que já existem.
