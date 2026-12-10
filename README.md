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
├── importer/      leitura de cifras em texto e, no futuro, outras fontes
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
- [ ] Etapa 2: visualizador, edição e transposição
- [ ] Etapa 3: repertórios, favoritos e pesquisa
- [ ] Etapa 4: rolagem automática e modo palco
- [ ] Etapa 5: importação por texto, compartilhamento e URL
- [ ] Etapa 6: backup, restauração, testes e otimização para tablets

## Testes

```
./gradlew testDebugUnitTest
```
