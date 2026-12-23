# Magazine

Интернет-магазин: витрина с корзиной и заказами, база данных и админ-панель.
Java 17+, Spring Boot, Thymeleaf, H2.

## Запуск

Нужен JDK 17 или новее. Maven скачается сам.

```bash
ADMIN_PASSWORD='ваш-пароль' ./mvnw spring-boot:run
```

Windows (PowerShell):

```powershell
$env:ADMIN_PASSWORD='ваш-пароль'; .\mvnw.cmd spring-boot:run
```

- Витрина: http://localhost:8080
- Админ-панель: http://localhost:8080/admin, логин `admin`

Если не задать `ADMIN_PASSWORD`, при каждом запуске создаётся новый пароль и пишется в лог.

## Настройки

| Переменная | По умолчанию | Что задаёт |
|---|---|---|
| `ADMIN_LOGIN` | `admin` | логин админа |
| `ADMIN_PASSWORD` | случайный | пароль админа |
| `PORT` | `8080` | порт |
| `DB_PATH` | `./data/magazine` | файл базы данных |

Валюта меняется в `src/main/resources/application.properties`, параметр `shop.currency`.

## База данных

Создаётся при первом запуске в папке `data/`. Таблицы и начальные товары описаны в
`src/main/resources/db/migration`. Чтобы начать с чистого склада, остановите приложение и удалите `data/`.

## Тесты и сборка

```bash
./mvnw package
java -jar target/magazine.jar
```
