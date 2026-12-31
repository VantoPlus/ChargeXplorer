<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="../../app/branding/ChargeXplorer-on-dark.png">
    <img src="../../app/branding/ChargeXplorer-on-light.png" alt="ChargeXplorer da VantoPlus" width="535">
  </picture>
</p>

<p align="center">
  <a href="https://github.com/VantoPlus/ChargeXplorer/releases"><img src="../images/download-pt.svg" width="365" alt="Baixar ChargeXplorer 0.9.0"></a><br>
  <strong>Public Preview · Android 8.0 ou superior · APK</strong><br>
  9 idiomas · Funciona offline · <a href="../../LICENSE">Licença MIT</a>
</p>

🌐 [English](../../README.md) · [Deutsch](README.de.md) · [Français](README.fr.md) · [Español](README.es.md) · **Português** · [Русский](README.ru.md) · [简体中文](README.zh.md) · [한국어](README.ko.md) · [日本語](README.ja.md)

[CSV · Import / Export](../CSV.md)

# ChargeXplorer · Planeje a recarga para a hora de sair

Quando começar a carregar para ter 90% de bateria pela manhã? Quanto vai custar e quanta energia vai chegar à bateria?

O **ChargeXplorer** ajuda a escolher a corrente e o tempo de espera antes de iniciar a recarga em corrente alternada. Registre sessões em AC e DC, compare custos e estime as perdas. Para inserir os dados manualmente, basta um dispositivo Android, sem conexão com o veículo.

## De 70% a 90% durante a noite

Faltam dez horas para sair, mas o temporizador só permite adiar o início em até quatro horas. Qual corrente usar?

![Três opções de corrente com tempo de espera e previsão de término](../images/plan-pt.png)

Neste exemplo, o ChargeXplorer sugere **10 A com quatro horas de espera**. A recarga leva 5 horas e 34 minutos. Sobram 26 minutos até a saída.

Confira as duas opções vizinhas. Com 8 A e três horas de espera, a recarga termina três minutos antes da saída. Com 12 A e quatro horas de espera, sobra 1 hora e 22 minutos.

Informe os dados da bateria e da rede, a corrente máxima por fase para uso contínuo e as opções do carregador. **Você ajusta a corrente e o temporizador no carregador.** O aplicativo não controla a recarga nem verifica a instalação elétrica. A estimativa considera potência constante. O frio ou a redução de potência no fim da recarga podem aumentar o tempo necessário.

## Quanto custou a recarga?

Em **Carregamento**, registre o início e o fim da sessão. Já saiu do posto? Insira a data e os horários reais mais tarde.

- **Com as leituras do medidor**, informe os valores antes e depois da recarga. A diferença é a energia consumida da rede.
- **Se tiver apenas o recibo**, informe a tarifa e o valor da energia sem estacionamento ou outras taxas. A 0,35 BYN por kWh, 11,90 BYN equivalem a 34 kWh.

| Histórico de recargas | Detalhes da sessão |
|:---:|:---:|
| ![Histórico de recargas](../images/history-pt.png) | ![Detalhes da sessão](../images/session-pt.png) |

Em **Histórico**, filtre por corrente alternada (AC) ou contínua (DC). Salve as tarifas por veículo ou altere o preço de uma única sessão.

## Quanta energia chegou à bateria?

Abra uma sessão para comparar o consumo da rede com o ganho de energia da bateria. Sem medições diretas, o aplicativo estima esse ganho pela variação do nível de carga (SOC), pela capacidade nominal e pelo estado de saúde da bateria (SOH).

Em 25 de dezembro, o medidor registrou **39,26 kWh**. A bateria recebeu cerca de **35,14 kWh**. A diferença foi de aproximadamente **4,12 kWh**, ou **10,5%** da energia consumida. A 0,35 BYN por kWh, a recarga custou **13,74 BYN**.

Exporte os dados de cada sessão em CSV para analisá-los em uma planilha.

## Compare as perdas

Em **Análise**, compare as perdas por nível de carga inicial, temperatura externa ou duração da recarga. Cada ponto representa uma sessão. Os resultados de AC e DC aparecem separadamente.

![Perdas estimadas nas sessões concluídas em AC e DC](../images/analysis-pt.png)

*As capturas de tela usam dados e tarifas de exemplo.*

## Primeiros passos

1. Baixe o APK em [Releases](https://github.com/VantoPlus/ChargeXplorer/releases) e instale em um dispositivo com Android 8.0 ou superior.
2. Na primeira vez, selecione **Settings → Language → Português**.
3. Em Configurações, escolha o veículo, a moeda e as tarifas. A moeda identifica os valores, sem conversão cambial.
4. Abra **Calcular corrente** para planejar a recarga ou **Carregamento** para registrá-la.

## Dados e permissões

Os perfis e o histórico ficam no dispositivo. As notificações opcionais permitem retomar uma sessão aberta. O acesso à rede é usado para a leitura opcional de dados via ADB local.

**O recurso ADB é experimental.** Use apenas com o veículo estacionado e com autorização do proprietário. A compatibilidade com modelos e versões de firmware específicos ainda não foi confirmada.

Confira os arquivos CSV e relatórios de diagnóstico antes de compartilhar. Eles podem conter quilometragem, histórico de recargas, pagamentos e dados do dispositivo. A partir do Android 10, uma cópia do relatório pode ser salva automaticamente em Downloads quando ele é gerado.

---

[Compilação e testes](../../README.md#build-and-test) · [Licença MIT](../../LICENSE) · [Termos de uso das imagens](../../app/BRANDING.md) · **VantoPlus**
