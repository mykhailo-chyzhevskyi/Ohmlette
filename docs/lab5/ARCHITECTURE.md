# Архітектура перевірки backend — №5

## До

DatasheetScreen одночасно створював BackendHealthClient, читав JSON через JSONObject, перевіряв status, складав повідомлення з exception і керував executor/Handler. Транспорт уже був окремим класом, але межі сценарію та тестованого стану не було. Це перевірено у коді 20525f2; точні фрагменти — SPEC.md.

## Після

```text
MainActivity (composition root)
  └─ HealthComposition.factory(repository)
       └─ HealthViewModel(CheckHealth(repository), worker, delivery)

HealthPanel → HealthViewModel → HealthController → CheckHealth
                                                  └─ HealthRepository
                                                       ├─ RealHealthRepository
                                                       │    └─ BackendHealthClient → GET /health
                                                       │       JSON → HealthDto → HealthMapper → ServerHealth
                                                       └─ FakeHealthRepository (керований результат)
```

```text
datasheets/health/
├─ HealthComposition.kt          вибір реалізації, Factory, worker/Handler
├─ domain/Health.kt              моделі, інтерфейс, валідація use case
├─ data/
│  ├─ HealthMapper.kt            API DTO → domain result
│  ├─ RealHealthRepository.kt    JSON-адаптер і категоризація exception
│  └─ FakeHealthRepository.kt    success/error без мережі
└─ presentation/
   ├─ HealthController.kt        переходи Idle/Loading/Success/Error
   ├─ HealthViewModel.kt         Compose state і життєвий цикл
   └─ HealthPanel.kt             відображення й дії користувача
```

BackendHealthClient залишається за старим шляхом datasheets/ як низькорівневий data-адаптер: тайм-аути 5 с, body ≤4096, без redirect. Його використовує тільки real repository. У domain та presentation немає HTTP/JSON/Context/URI Android. java.net.URI у use case — лише JVM-перевірка введеної адреси.

HealthController — частина presentation, що не залежить від Android: передає роботу worker, повертає результат через delivery. ViewModel відображає його стан у Compose й закриває controller/worker при onCleared. JVM-тести керують обома чергами. Android-тести окремо перевіряють реальний JSONObject і ViewModel, отриманий із Factory з fake repository.

Ручний DI: repository → CheckHealth → ViewModel через конструктори; реалізація обирається у HealthComposition.factory. Для fake достатньо передати FakeHealthRepository у цей composition root, екран не змінюється. У робочій збірці типово обрано real.

Категорії: InvalidInput, Network, Timeout, Server, InvalidResponse, Unexpected. UI отримує категорію та власне українське повідомлення, не exception чи stack trace. HTTP status=200 недостатньо: status JSON має бути ok. Без ai зберігається старий fallback «status: ok».

Розширення після рефакторингу: retry доступний лише в Error й повторює його endpoint. Loading блокує дублювання; зміна адреси повертає Idle та прибирає старий retry. generation відкидає застаріле завершення; це не фізичне скасування HTTP.

## Межі

Рефакторинг стосується GET /health. POST /v1/cards і вибір PDF ще залишаються в DatasheetScreen, історія — у своєму пакеті. Backend та модель не змінені. Не називаємо весь застосунок Clean Architecture. Стан health живе в Activity ViewModel, але не зберігається після загибелі процесу. Нових бібліотек не додано.
