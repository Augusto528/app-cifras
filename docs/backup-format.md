# Formato do arquivo de backup

O backup é um arquivo JSON (UTF-8) criado em **Configurações → Backup e restauração → Fazer backup**.
Ele contém todas as músicas, com a cifra estruturada, e todos os repertórios.

## Estrutura

```json
{
  "format": "cifras-backup",
  "formatVersion": 1,
  "exportedAt": 1765411200000,
  "appVersion": "0.1.10",
  "songs": [ ... ],
  "setlists": [ ... ]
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
| `songIds` | lista de texto | Músicas na ordem do repertório (ids de `songs`). |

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
