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

**0.9.0** · Exporte todo o histórico antes de atualizar. Versões anteriores não leem os novos registros. Procure atualizações em ⓘ. A conexão com o veículo é experimental.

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

## Onde se perderam os 4 kWh?

*Ilustrações da interface 0.9.0 com dados de exemplo. As demais capturas mostram uma versão anterior.*

Escolha AC ou DC e o local da recarga. Em casa, registre as duas leituras do medidor e, se possível, a energia fornecida pelo carregador. Em uma estação pública, informe os kWh do recibo. As perdas do lado da rede são desconhecidas.

![Tipo de carga](../images/types-pt.png)

O medidor registra 40 kWh, o carregador fornece 38 kWh e o carro indica um ganho de 36 kWh na bateria. Perdem-se 2 kWh até a saída do carregador e mais 2 kWh até a bateria. São 4 kWh no total, ou 10% da energia da rede.

![Resumo](../images/losses-pt.png)

Por que a segunda coluna é diferente? Com capacidade de 60 kWh e SOH de 98%, passar de 20% para 80% de carga resulta em um ganho estimado de 35,28 kWh. Compare com a leitura do carro. Cada percentual considera a energia que entra na respectiva etapa.

**Histórico · Editar**

Corrija uma leitura no histórico e compare os resultados antes de salvar. Filtre por tipo de recarga ou período e exporte a seleção em CSV. A prévia da importação mostra quantas duplicatas serão ignoradas.

Em **Histórico**, filtre por corrente alternada (AC) ou contínua (DC). Salve as tarifas por veículo ou altere o preço de uma única sessão.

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
