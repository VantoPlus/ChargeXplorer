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

**0.9.0** · Exporta todo el historial antes de actualizar. Las versiones anteriores no leen las entradas nuevas. Busca actualizaciones en ⓘ. La conexión con el vehículo sigue siendo experimental.

[CSV · Import / Export](../CSV.md)

# ChargeXplorer · Planifica la carga según tu hora de salida

¿A qué hora conviene empezar a cargar para llegar al 90 % por la mañana? ¿Cuánto costará y qué parte de la energía pagada llegará a la batería?

**ChargeXplorer** te ayuda a elegir la corriente y el inicio diferido para la carga en corriente alterna. Registra sesiones de AC y DC, compara costes y estima las pérdidas. Para introducir los datos a mano basta con un dispositivo Android, sin conexión al vehículo.

## Del 70 al 90 % en diez horas

¿Qué corriente necesitas para pasar del 70 al 90 % si sales dentro de diez horas?

![Del 70 al 90 % en diez horas](../images/plan-es.png)

Si empiezas ahora, la carga tarda unas 9 h 28 min a **6 A** y 7 h 6 min a **8 A**. El cálculo supone una capacidad nominal de 60 kWh, un SOH del 98 % y pérdidas del 10 %.

Introduce los datos de la batería y de la red, el límite de corriente admisible por fase en uso continuado y los ajustes disponibles en el cargador. **Tú ajustas la intensidad y el temporizador.** La aplicación no controla la carga ni comprueba la instalación eléctrica. El cálculo supone una potencia constante. El frío o una bajada de potencia al final pueden alargar la carga.

## ¿Cuánto costó la carga?

En **Carga**, registra el inicio y el final de la sesión. Si ya te has ido de la estación, puedes añadir la fecha y las horas reales más tarde.

- **Con las lecturas del contador**, introduce los valores inicial y final. La diferencia indica la energía tomada de la red.
- **Si solo tienes el recibo**, introduce la tarifa y el importe de la energía sin aparcamiento ni otros cargos. A 0,35 BYN por kWh, 11,90 BYN equivalen a 34 kWh.

## ¿Dónde se perdieron los 4 kWh?

*Capturas de ChargeXplorer 0.9.0 en Android 12L con datos de ejemplo.*

Elige AC o DC y el lugar de carga. En casa, anota las dos lecturas del contador y, si es posible, la energía que entregó el cargador. En una estación pública, introduce los kWh del recibo. Las pérdidas del lado de la red se desconocen.

![Tipo de carga](../images/types-es.png)

El contador registra 40 kWh, el cargador entrega 38 kWh y el coche indica que la batería ganó 36 kWh. Se pierden 2 kWh hasta la salida del cargador y otros 2 kWh hasta la batería. En total son 4 kWh, el 10 % de la energía de la red.

![Resumen](../images/losses-es.png)

¿Por qué cambia la segunda columna? Con una capacidad de 60 kWh y un SOH del 98 %, pasar del 20 al 80 % de carga supone unos 35,28 kWh. Compara la estimación con la lectura del coche. Cada porcentaje se calcula sobre la energía que entra en esa etapa.

**Historial · Editar**

Corrige una lectura en el historial y compara los resultados antes de guardar. Filtra por tipo de carga o periodo y exporta la selección a CSV. La vista previa de la importación indica cuántos duplicados se omitirán.

![Historial de cargas AC y DC](../images/history-es.png)

En **Historial**, filtra por corriente alterna (AC) o continua (DC). Guarda tarifas por vehículo o cambia el precio para una sola sesión.

## Compara las pérdidas

Compara el consumo y las pérdidas de las cargas seleccionadas. Cada etapa incluye solo las sesiones con las lecturas necesarias.

![Compara el consumo y las pérdidas de las cargas seleccionadas. Cada etapa incluye solo las sesiones con las lecturas necesarias.](../images/analysis-es.png)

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
