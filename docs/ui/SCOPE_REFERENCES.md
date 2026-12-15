# Осцилограф: джерела натхнення

Переглянуто13.12.2026:

- [neowon](https://github.com/serjster/neowon): перетягувані часові/амплітудні курсори, readouts, measurement guides та окремі timebase/voltage controls. Для Ohmlette беремо принцип вимірювання курсорами й видимих шкал.
- [OpenOSC](https://github.com/bve/OpenOSC): поєднання каналів, вимірювань і курсорів у приладовому екрані. GPL3; код не копіювався.
- [HScope materials](https://github.com/martinloren/HScope): матеріали про Android-осцилограф; репозиторій не прирівнюється до повного відкритого коду застосунку.

Реалізація Ohmlette — власний Kotlin/Compose поверх ScopeFrame. Не заявляємо апаратний trigger, реальний ADC/sample rate або реальне захоплення сигналу. Сигнал є аналітичною моделлю калькулятора. 1/Δt — обернений інтервал курсорів, а не автоматично виміряна частота.
