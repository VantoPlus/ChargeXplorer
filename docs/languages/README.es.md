<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="../../app/branding/ChargeXplorer-on-dark.png">
    <img src="../../app/branding/ChargeXplorer-on-light.png" alt="ChargeXplorer de VantoPlus" width="535">
  </picture>
</p>

<p align="center">
  <a href="https://github.com/VantoPlus/ChargeXplorer/releases"><img src="../images/download-es.svg" width="365" alt="Descargar ChargeXplorer 0.9.0"></a><br>
  <strong>Public Preview · Android 8.0 o posterior · APK</strong><br>
  9 idiomas · Funciona sin conexión · <a href="../../LICENSE">Licencia MIT</a>
</p>

🌐 [English](../../README.md) · [Deutsch](README.de.md) · [Français](README.fr.md) · **Español** · [Português](README.pt.md) · [Русский](README.ru.md) · [简体中文](README.zh.md) · [한국어](README.ko.md) · [日本語](README.ja.md)

[CSV · Import / Export](../CSV.md)

# ChargeXplorer · Planifica la carga según tu hora de salida

¿A qué hora conviene empezar a cargar para llegar al 90 % por la mañana? ¿Cuánto costará y qué parte de la energía pagada llegará a la batería?

**ChargeXplorer** te ayuda a elegir la corriente y el inicio diferido para la carga en corriente alterna. Registra sesiones de AC y DC, compara costes y estima las pérdidas. Para introducir los datos a mano basta con un dispositivo Android, sin conexión al vehículo.

## Del 70 al 90 % en una noche

Faltan diez horas para salir y el temporizador solo permite retrasar el inicio cuatro horas. ¿Qué intensidad eliges?

![Tres intensidades con el retraso de inicio y la hora prevista de finalización](../images/plan-es.png)

En este ejemplo, ChargeXplorer propone **10 A con cuatro horas de retraso**. La carga dura 5 horas y 34 minutos. Quedan 26 minutos de margen.

Compara los dos niveles contiguos. Con 8 A y tres horas de retraso, la carga termina tres minutos antes de salir. Con 12 A y cuatro horas de retraso, el margen es de 1 hora y 22 minutos.

Introduce los datos de la batería y de la red, el límite de corriente admisible por fase en uso continuado y los ajustes disponibles en el cargador. **Tú ajustas la intensidad y el temporizador.** La aplicación no controla la carga ni comprueba la instalación eléctrica. El cálculo supone una potencia constante. El frío o una bajada de potencia al final pueden alargar la carga.

## ¿Cuánto costó la carga?

En **Carga**, registra el inicio y el final de la sesión. Si ya te has ido de la estación, puedes añadir la fecha y las horas reales más tarde.

- **Con las lecturas del contador**, introduce los valores inicial y final. La diferencia indica la energía tomada de la red.
- **Si solo tienes el recibo**, introduce la tarifa y el importe de la energía sin aparcamiento ni otros cargos. A 0,35 BYN por kWh, 11,90 BYN equivalen a 34 kWh.

| Historial de cargas | Detalle de la sesión |
|:---:|:---:|
| ![Historial de cargas](../images/history-es.png) | ![Detalle de la sesión](../images/session-es.png) |

En **Historial**, filtra por corriente alterna (AC) o continua (DC). Guarda tarifas por vehículo o cambia el precio para una sola sesión.

## ¿Cuánta energía llegó a la batería?

Abre una sesión para comparar el consumo de red con el aumento de energía de la batería. Si faltan lecturas directas, la aplicación lo estima a partir del cambio en el nivel de carga (SOC), la capacidad nominal y el estado de salud (SOH).

El 25 de diciembre, el contador registró **39,26 kWh**. La batería ganó unos **35,14 kWh**. La diferencia fue de unos **4,12 kWh**, el **10,5 %** de la energía consumida. Con una tarifa de 0,35 BYN por kWh, la carga costó **13,74 BYN**.

Puedes exportar los datos de cada sesión a CSV para analizarlos en una hoja de cálculo.

## Compara las pérdidas

En **Análisis**, compara las pérdidas según el nivel de carga inicial, la temperatura exterior o la duración de la sesión. Cada punto representa una carga. Los resultados de AC y DC se muestran por separado.

![Pérdidas estimadas en las sesiones de AC y DC finalizadas](../images/analysis-es.png)

*Las capturas utilizan datos y tarifas de ejemplo.*

## Primeros pasos

1. Descarga el APK desde [Releases](https://github.com/VantoPlus/ChargeXplorer/releases) e instálalo en Android 8.0 o posterior.
2. La primera vez, elige **Settings → Language → Español**.
3. En Ajustes, selecciona el vehículo, la moneda y las tarifas. La moneda solo identifica los importes, no se hacen conversiones.
4. Abre **Calcular corriente** para planificar la carga o **Carga** para registrarla.

## Datos y permisos

Los perfiles y el historial se guardan en el dispositivo. Las notificaciones opcionales permiten volver a una sesión abierta. El acceso a la red se utiliza para la lectura opcional mediante ADB local.

**La función ADB es experimental.** Úsala solo con el vehículo estacionado y con permiso del propietario. La compatibilidad con modelos y versiones de firmware concretos está pendiente de confirmación.

Revisa los archivos CSV y los informes de diagnóstico antes de compartirlos. Pueden incluir kilometraje, historial de cargas, pagos y datos del dispositivo. A partir de Android 10 puede guardarse automáticamente una copia del informe en Descargas al generarlo.

---

[Compilación y pruebas](../../README.md#build-and-test) · [Licencia MIT](../../LICENSE) · [Condiciones de uso de las imágenes](../../app/BRANDING.md) · **VantoPlus**
