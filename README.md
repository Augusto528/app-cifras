# Cifras

Aplicativo Android pessoal de cifras, 100% offline, sem anúncios, sem conta e sem servidores.
Feito para o Galaxy Tab S10+ (funciona em qualquer Android 8 ou mais novo).

## Como instalar no tablet

1. No tablet, abra a página [Releases](../../releases) deste repositório (precisa estar logado no GitHub).
2. Baixe o arquivo `cifras-N.apk` da release **Última versão**.
3. Abra o arquivo e permita a instalação de apps desta fonte quando o Android pedir.

Com a chave de assinatura configurada (ver [docs/assinatura.md](docs/assinatura.md)), toda versão
nova instala por cima da anterior sem apagar suas músicas.

## Tecnologias

Kotlin, Jetpack Compose (Material 3), Room/SQLite, MVVM, Navigation Compose, DataStore,
kotlinx.serialization. Build com Gradle e Android Gradle Plugin 9; o GitHub Actions compila,
roda os testes e publica o APK a cada envio para `main`.

## Estrutura

```
app/src/main/java/com/augusto/cifras/
├── data/          banco Room, entidades, DAOs, repositórios
├── domain/        modelo da música e da cifra, regras musicais (acordes, notas)
├── importer/      leitura de cifras em texto e fontes por link (SourceRegistry)
├── navigation/    rotas e NavHost
├── presentation/  telas e componentes Compose
└── settings/      preferências (a partir da Etapa 3)
```

## Formato interno da cifra

A cifra é salva como JSON estruturado (`SongContent`): seções (intro, verso, refrão, ponte,
solo, observação) com linhas; cada linha de letra é dividida em segmentos `acorde + trecho da letra`.
Isso permite transpor acordes sem tocar na letra. Tablaturas são preservadas como texto.

## Etapas

- [x] Etapa 0: projeto e build automático do APK
- [x] Etapa 1: estrutura, navegação, banco Room e cadastro de músicas
- [x] Etapa 2: visualizador, edição e transposição
- [x] Etapa 3: repertórios, favoritos e pesquisa
- [x] Etapa 4: rolagem automática e modo palco
- [x] Etapa 5: importação por texto, compartilhamento e URL
- [x] Etapa 6: backup, restauração, testes e otimização para tablets

## Como usar

- **Adicionar música:** "Nova música" para digitar, ou "Importar" para colar uma cifra copiada.
- **Do Cifra Club:** Importar → Buscar no Cifra Club abre o site dentro do app; na música, toque em
  "Importar esta cifra". O texto só é lido quando você toca no botão, como copiar e colar; o app não
  baixa nada sozinho (o Cifra Club não oferece API oficial). Copiar e colar continua disponível.
  A internet é usada só nesse navegador; o resto do app funciona offline.
- **Tocar:** na cifra, ajuste tom, fonte e rolagem na barra de baixo; "Modo palco" deixa só a cifra
  em tela cheia, com a tela sempre ligada.
- **Repertórios:** no topo da biblioteca; "Tocar em sequência" passa de uma música para a outra.
- **Acordes:** a faixa no topo da cifra mostra os acordes no tom atual; toque num deles para ver o
  diagrama. O instrumento (violão ou teclado) é escolhido em Configurações, na janela do acorde ou no
  botão "Acordes" da biblioteca, que também consulta qualquer acorde. O modo palco segue essa escolha.
  Os desenhos são gerados no próprio app, sem tabela baixada.
- **Fonte da cifra:** Configurações → Cifra. Licenças das fontes em [docs/fontes.md](docs/fontes.md).
- **Partituras:** na tela inicial, toque em "Partituras" (ao lado de "Cifras") e importe PDFs pelo
  botão "+". Elas abrem num leitor próprio, podem ser anotadas com a S Pen e entram nos repertórios
  junto com as cifras.
- **Pastas:** agrupam cifras e partituras por tipo, sem tirá-las da tela inicial, que continua
  mostrando tudo. Uma música pode estar em várias pastas e subpastas. Adicione pelo menu da cifra
  ou segurando uma cifra para escolher várias (como na galeria); a seleção também adiciona a um
  repertório. Dentro de uma pasta, o ícone de repertório cria um repertório com o conteúdo dela.
- **Backup:** Configurações → Backup e restauração. O arquivo é um .zip com as músicas, os
  repertórios e os PDFs das partituras. Formato em [docs/backup-format.md](docs/backup-format.md).

## Testes

```
./gradlew testDebugUnitTest
```
