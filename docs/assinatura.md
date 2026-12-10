# Assinatura do APK

O Android só instala uma versão nova por cima da anterior se as duas forem assinadas com a
mesma chave. Por isso o build de release usa uma chave fixa, guardada como segredo do GitHub
Actions (nunca no código).

Segredos esperados em *Settings → Secrets and variables → Actions*:

| Segredo | Conteúdo |
|---|---|
| `KEYSTORE_BASE64` | arquivo `.jks` codificado em base64 |
| `KEYSTORE_PASSWORD` | senha do keystore (e da chave) |
| `KEY_ALIAS` | apelido da chave dentro do keystore |

Sem esses segredos, o workflow ainda gera um APK instalável, assinado com uma chave de debug
temporária. Nesse caso, para instalar uma versão nova pode ser preciso desinstalar a anterior.
