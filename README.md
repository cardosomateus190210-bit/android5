# AETHER Monitor - Android v5.1

App Android de verdade (WebView nativo) para o site da sua ESP32 AETHER v5.1.
Nao precisa mudar nada no codigo da ESP32 que ja esta funcionando.

## Como funciona
- Ao abrir, o app acessa `http://192.168.88.208/` na mesma rede Wi-Fi.
- O app exibe o **dashboard original v5.1** com dados em tempo real, graficos,
  estatisticas, alertas e configuracoes do ESP32.
- O botao de engrenagem permite trocar o IP e salva o valor no celular.
- O botao de recarregar atualiza o site.
- Se nao encontrar a placa, o app mostra orientacoes e um botao de reconectar.
- Exportar CSV abre o seletor de arquivos Android para salvar o historico.
- Nao exige login nem internet publica. Apenas rede local.

## Montar APK pelo GitHub Actions (SEM Android Studio)
1. Crie um repositorio no GitHub (pode ser privado).
2. Coloque **o conteudo desta pasta na raiz do repositorio**. A pasta
   `.github/workflows/` deve ser enviada junto (inclusive arquivos ocultos).
3. Abra a aba **Actions** do repositorio.
4. Clique em **Gerar APK Android - AETHER**, depois **Run workflow**.
   O push para `main` ou `master` tambem dispara a compilacao.
5. Quando a compilacao terminar, abra o workflow e baixe o artefato
   **AETHER-v5.1-Android-APK**. Extraia `app-debug.apk` do ZIP baixado.
6. Passe o APK para o seu celular Android, abra e permita a instalacao
   dessa origem se o Android solicitar.
7. Conecte o celular na **mesma rede Wi-Fi** que a ESP32 e abra o app.

OBS: O APK e de teste (assinado com chave debug gerada no GitHub). Para uma
versao publica ou atualizacoes sem reinstalar, configure assinatura release.

## Montar APK pelo Android Studio
1. Abra o Android Studio no seu computador e escolha **Open**.
2. Selecione esta pasta `AETHER_Android_v5_1`.
3. Use **JDK 17** e permita baixar Android SDK 35, Gradle 8.9 e AGP 8.7.3.
   O projeto contem `gradle/wrapper/gradle-wrapper.properties`, mas nao
   inclui o `gradle-wrapper.jar`. Se precisar, configure Gradle 8.9 no IDE
   ou gere um wrapper com `gradle wrapper --gradle-version 8.9`.
4. Use **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
5. APK gerado em `app/build/outputs/apk/debug/app-debug.apk`.

## Se nao abrir
- Confira no Monitor Serial qual e o IP atual da ESP32.
- No celular, abra o IP pelo navegador para testar o acesso local.
- Toque na engrenagem do app para mudar o IP.
- O ESP32 aceita Wi-Fi de 2,4 GHz; celular pode estar em 5 GHz desde que
  o roteador permita comunicacao entre os dispositivos.
- Redes com isolamento de clientes/AP podem impedir o acesso.
- Se o ESP32 estiver desligado, o app mostrara 'Sem conexao'.

## Importante sobre seguranca
O servidor da ESP32 usa HTTP, pois este firmware nao implementa HTTPS.
O aplicativo permite HTTP para conexao local e restringe a configuracao a
enderecos IPv4 privados. Mesmo assim, a comunicacao nao e criptografada.
Utilize uma rede Wi-Fi confiavel. Qualquer pessoa na mesma rede que tenha
acesso ao IP podera visualizar o painel e alterar os limites de alerta.

## O que foi e o que nao foi testado
- Estrutura Android completa; layout, iconografia, fontes e recursos XML.
- As rotas consumidas sao do firmware **AETHER v5.1 CORRIGIDO**:
  `/`, `/api/data`, `/api/config`, `/api/csv` e `/health`.
- Este ambiente nao possui Android SDK / Gradle instalados nem acesso aos
  repositorios de download: **APK nao compilado aqui**.
- A compilacao final e teste no celular devem ser feitos no Android Studio
  ou GitHub Actions.

## Estrutura
`app/src/main/java/br/com/aether/monitor/MainActivity.java`: app Android.
`app/src/main/res/layout/activity_main.xml`: interface nativa.
`app/src/main/AndroidManifest.xml`: permissoes.
`.github/workflows/build-android-apk.yml`: automatizacao para gerar APK.
