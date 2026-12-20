# OmniRoy

Всенаправленная мобильная платформа на четырёх колёсах Mecanum для экспериментов с роевой робототехникой. Arduino Nano управляет моторами; для бортового компьютера разрабатывается отдельное приложение на Java.

![Реальный прототип OmniRoy на стенде](omniroy-prototype.jpg)

*Кадр стендового испытания прототипа.*

## Ветки

| Ветка | Что в ней |
| --- | --- |
| [`main`](https://github.com/MrRodikolion/OmniRoy/tree/main) | Основная ветка: прошивка Nano и начальный каркас Java-приложения. |
| [`dettest`](https://github.com/MrRodikolion/OmniRoy/tree/dettest) | Экспериментальная прошивка с отдельными модулями моторов, энкодеров, UART и PID. Также есть Java-управление с клавиатуры. |
| [`new`](https://github.com/MrRodikolion/OmniRoy/tree/new) | Версия до разбиения прошивки на модули. Здесь уже есть Java-управление WASD и код для UART. |
| [`aislop`](https://github.com/MrRodikolion/OmniRoy/tree/aislop) | Ранняя реорганизация проекта: прошивка и Java вынесены в отдельные каталоги. |
| [`ltrying`](https://github.com/MrRodikolion/OmniRoy/tree/ltrying) | Ранний черновик алгоритма управления моторами. |

В `new` и `dettest` окно WASD пока выводит команды только в консоль. Передача на Arduino в приложении не включена.

## Сборка

```sh
pio run --project-dir firmware
mvn -f sbc-app/pom.xml test package
```

Прошивка лежит в [`firmware/`](firmware), приложение на Java 17 — в [`sbc-app/`](sbc-app), вспомогательные команды — в [`scripts/`](scripts). Команды для Arduino передаются через UART на 115200 бод в формате `угол,скорость`.

[Отчёт по OmniRoy (PDF)](omniroy-report.pdf)

