# Liquid Panel

Módulo Xposed em Kotlin que deixa a One UI 5.1 em vidro líquido: painel rápido, launcher, Configurações e barra de status.

<img src="docs/app.png" width="270" alt="Tela de ajustes do Liquid Panel">

> **Testado só no Galaxy M52 5G (SM-M526B, build M526BXXS7CYD2), One UI 5.1, Android 13, com Vector 2.2.**
> Em outra versão da One UI, partes do módulo podem não funcionar. Cada parte é ligada separadamente: se uma falhar, o log do módulo diz qual, e as outras continuam.

## O que muda

- **Painel rápido:** fundo transparente com desfoque leve. Atalhos, botões e barra de brilho viram vidro, com refração feita em shader (AGSL).
- **Notificações e volume:** cartões e barra de volume de vidro. Na tela de bloqueio o vidro das notificações desliga, para não refletir a última tela aberta.
- **Barra de status:** bateria em anel com o número no meio, Wi-Fi e sinal na cor da paleta do sistema.
- **Relógio:** pílula em volta da hora e segundos, cada um com sua opção. Com os segundos ligados, o contorno dá uma volta por minuto.
- **Ocultar ícones:** relógio, bateria, Wi-Fi, avião, alarme e outros, sem reiniciar.
- **One UI Home:** pastas, pesquisa e dock de vidro, e gaveta de apps sem desfocar o papel de parede.
- **Configurações:** visual inspirado no iOS, com título grande, busca no topo e cartões de vidro. Só no modo escuro.
- **MT Manager:** papel de parede no fundo e ícones em verde.
- **Dois toques para apagar a tela:** quando usado com o [Liquid Launcher](https://github.com/trick0xc/liquid-launcher).
- **Animação de rolagem:** 15 efeitos em qualquer app com ListView, GridView ou RecyclerView.

## Instalar

1. Tenha root e um framework compatível com a API legada do Xposed, como Vector ou LSPosed.
2. Instale o APK da [página de releases](../../releases) e ative o módulo.
3. Marque no escopo: Interface do sistema, One UI Home e Configurações. Para a animação de rolagem, marque também os apps que quiser.
4. Para ocultar ícones e para o relógio mudar na hora, libere a permissão pelo PC:

   ```
   adb shell pm grant io.github.trick0xc.liquidpanel android.permission.WRITE_SECURE_SETTINGS
   ```

5. Reinicie o celular.

## Se algo der errado

Desative o módulo no gerenciador. Se a interface não abrir, use o adb com root:

```
adb shell su -c "sh /data/adb/lspd/cli modules disable io.github.trick0xc.liquidpanel"
```

O comando acima é do Vector. Não marque apps de banco, jogos com anticheat nem apps modificados que conferem a própria assinatura: eles podem fechar sozinhos com qualquer módulo no escopo.

## Limites

- O fundo do painel é uma captura feita na hora em que ele abre, então um vídeo atrás aparece parado.
- A animação não funciona em jogos nem em apps feitos com Compose ou Flutter.

## Compilar

Precisa de JDK 21, Android SDK (build-tools 36.0.0 e platform 36) e dos jars do compilador Kotlin, que já vêm na pasta `lib` do Gradle 8.9.

```
export ANDROID_HOME=/caminho/android-sdk
export KOTLIN_LIB=/caminho/gradle-8.9/lib
export KEYPASS=sua-senha
./build.sh
```

## Créditos

Os efeitos de rolagem foram refeitos a partir do [Cask 3](https://github.com/ryannair05/Cask-3), de Ryan Nair.

Licença: [Apache 2.0](LICENSE).
