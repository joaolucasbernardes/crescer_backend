# Certificados extras de CA (build)

Coloque aqui arquivos `.crt` (PEM, um certificado por arquivo) de **autoridades
certificadoras adicionais** que precisem ser confiadas durante o build da imagem —
tipicamente a raiz de um antivírus ou proxy corporativo que faz **inspeção TLS** na rede
de desenvolvimento (ex.: Avast, ESET, Zscaler).

Sem isso, o **Maven** dentro do container falha ao baixar dependências do Maven Central com
`PKIX path building failed: unable to find valid certification path`, porque a JVM não
confia no certificado injetado pela inspeção. O `Dockerfile` importa cada `.crt` deste
diretório no truststore do JDK (`cacerts`) antes de rodar o build.

Os `.crt` deste diretório **não são versionados** (ver `.gitignore`): são específicos da
máquina/rede e não pertencem ao repositório. Em uma rede sem inspeção TLS (incluindo o CI),
nada precisa ser feito aqui.

## Como exportar a raiz no Windows (PowerShell)

```powershell
$avast = Get-ChildItem Cert:\LocalMachine\Root, Cert:\CurrentUser\Root |
         Where-Object { $_.Subject -match 'Avast' } | Select-Object -First 1
$b64 = [Convert]::ToBase64String($avast.RawData, 'InsertLineBreaks')
"-----BEGIN CERTIFICATE-----`r`n$b64`r`n-----END CERTIFICATE-----" |
  Set-Content -Encoding ascii docker/certs/extra-ca.crt
```
