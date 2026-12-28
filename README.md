# Cifras

Aplicativo Android pessoal de cifras, que funciona offline, sem anúncios e sem servidores próprios. A
sincronização entre aparelhos, pelo Google Drive, é opcional.
Feito para o Galaxy Tab S10+ (funciona em qualquer Android 8 ou mais novo).

## Como instalar no tablet

1. No tablet, abra a página [Releases](../../releases) deste repositório (precisa estar logado no GitHub).
2. Baixe o arquivo `cifras-N.apk` da release marcada como **Latest** (a mais nova; as 2 anteriores ficam de reserva).
3. Abra o arquivo e permita a instalação de apps desta fonte quando o Android pedir.

Com a chave de assinatura configurada (ver [docs/assinatura.md](docs/assinatura.md)), toda versão
nova instala por cima da anterior sem apagar suas músicas.

Depois da primeira instalação, o próprio app avisa quando há versão nova (ver "Atualização" em
[Como usar](#como-usar)).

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

- **Modos:** o celular abre no modo **Editor** (cifras, partituras, repertórios, calendário e busca no
  Cifra Club, sem as funções de palco) e o tablet no modo **Apresentador** (tudo, com palco, rolagem,
  metrônomo, ensaio, S Pen, pedal e dicionário de acordes). Dá para trocar em Configurações →
  Aparência; a escolha vale só para aquele aparelho.
- **No celular:** linhas compridas da cifra continuam embaixo, com os acordes junto da letra. As
  anotações da S Pen continuam guardadas, mas não aparecem no modo Editor com a tela em pé.
- **Adicionar música:** "Nova música" para digitar, ou "Importar" para colar uma cifra copiada.
- **Do Cifra Club:** Importar → Buscar no Cifra Club abre o site dentro do app; na música, toque em
  "Importar esta cifra". O texto só é lido quando você toca no botão, como copiar e colar; o app não
  baixa nada sozinho (o Cifra Club não oferece API oficial). Copiar e colar continua disponível.
  Fora esse navegador, a internet só é usada para buscar versões novas do app e, se ligada, na sincronização;
  o resto funciona offline.
- **Tocar:** na cifra, ajuste tom, fonte e rolagem na barra de baixo; "Modo palco" deixa só a cifra
  em tela cheia, com a tela sempre ligada.
- **Recolher partes:** na tela da música e no palco, tocar numa etiqueta (Refrão, Parte 1...) recolhe
  aquela parte e as de baixo sobem; partes recolhidas seguidas ficam com as etiquetas lado a lado.
  Num repertório, as partes recolhidas ficam salvas naquele item; fora dele, valem só enquanto a
  música está aberta. Segurar a etiqueta muda o nome dela (fica salvo na música).
- **Repertórios:** no topo da biblioteca; "Tocar em sequência" passa de uma música para a outra.
- **Acordes:** a faixa no topo da cifra mostra os acordes no tom atual; toque num deles para ver o
  diagrama. O instrumento (violão ou teclado) é escolhido em Configurações, na janela do acorde ou no
  botão "Acordes" da biblioteca, que também consulta qualquer acorde. O modo palco segue essa escolha.
  Os desenhos são gerados no próprio app, sem tabela baixada.
- **Fonte da cifra:** Configurações → Cifra. Licenças das fontes em [docs/fontes.md](docs/fontes.md).
- **Partituras:** na tela inicial, toque em "Partituras" (ao lado de "Cifras") e importe PDFs pelo
  botão "+". Elas abrem num leitor próprio, podem ser anotadas com a S Pen e entram nos repertórios
  junto com as cifras.
- **Filtros:** cifras e partituras têm os mesmos filtros (favoritas, artista e ordem, inclusive
  "Mais tocadas").
- **Prévia:** com o tablet deitado ou em pé, tocar numa cifra ou partitura abre a prévia ao lado; "Abrir" abre
  a tela completa. Sem nada tocado, a lista usa a largura toda. Dá para desligar em Configurações → Aparência → Prévia na biblioteca.
- **Cores:** Cifras e Partituras têm cada uma sua cor (Configurações → Aparência). Os seletores de
  cor (destaque, acordes, pastas, separadores) têm uma roda de cores e mostram as 3 últimas usadas.
- **Pastas:** agrupam cifras e partituras por tipo, sem tirá-las da tela inicial, que continua
  mostrando tudo. Uma música pode estar em várias pastas e subpastas. Adicione pelo menu da cifra
  ou segurando uma cifra para escolher várias (como na galeria); a seleção também adiciona a um
  repertório. Dentro de uma pasta, o ícone de repertório cria um repertório com o conteúdo dela.
- **Versões:** no menu ⋮ da cifra, "Versões" cria uma cópia para um arranjo próprio (letra, acordes,
  tom e notas independentes). Só a principal aparece na biblioteca, com a marca "N versões"; a
  pesquisa mostra todas. No repertório, cada item escolhe a versão que vai tocar.
- **Lista de repertórios:** cada repertório pode ter a data do evento; os próximos ficam no topo e
  os que já passaram vão para "Arquivados". O cartão mostra quantas músicas e a duração somada. Dá
  para pesquisar, duplicar e compartilhar (um .zip que o app importa pelo botão de abrir arquivo).
  Dentro do repertório, uma linha mostra o tom de cada música na ordem.
- **Adicionar ao repertório:** a fileira de pastas acima da lista filtra as músicas (junto com a
  pesquisa), e "Adicionar a pasta inteira" põe tudo de uma pasta de uma vez.
- **Repertórios:** tom e capo mudados tocando num repertório valem só para ele. Também dá para pôr
  separadores coloridos ("Louvor", "Intervalo") e uma nota em cada item. Ao adicionar uma música que
  já está no repertório, o app avisa e deixa colocar de novo.
- **Ouvir:** com um link salvo na música (preenchido ao importar do Cifra Club, quando a página tem o
  vídeo, ou digitado no editor) e com internet, aparece o botão "Ouvir".
- **Exportar PDF:** na cifra (menu ⋮) ou no repertório, escolhendo entre a cifra completa e só a letra.
  As partituras em PDF (itens do repertório ou ligadas às cifras) entram junto; dá para desmarcar.
- **Pedal:** Configurações → Pedal escolhe o que cada botão faz, ensina botões novos, define quanto a
  página anda e o segurar para trocar de música.
- **Desfazer:** depois de excluir uma música, partitura, pasta ou repertório, o aviso embaixo tem
  "Desfazer".
- **Atualização:** ao abrir, o app procura uma versão nova nas releases do GitHub. Se houver, mostra uma
  tela que baixa o APK (sozinha no Wi-Fi; nos dados móveis, só ao tocar em "Baixar") e abre o
  instalador do Android. Também fica em Configurações → Atualização. Sem internet, nada aparece.
- **Sincronização:** Configurações → Sincronização deixa a biblioteca igual no tablet e no celular, pelo
  Google Drive. Precisa de um cadastro gratuito no Google, uma vez só: [docs/sincronizacao.md](docs/sincronizacao.md).
- **Backup:** Configurações → Backup e restauração. O arquivo é um .zip com as músicas, os
  repertórios e os PDFs das partituras. O backup automático grava sempre o mesmo arquivo, que pode
  ficar no Google Drive (escolhido pelo seletor de arquivos do Android, sem login no app).
  Formato em [docs/backup-format.md](docs/backup-format.md).

## Testes

```
./gradlew testDebugUnitTest
```
