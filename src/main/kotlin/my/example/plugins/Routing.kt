package my.example.plugins

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.call
import io.ktor.server.http.content.staticFiles
import io.ktor.server.request.receive
import io.ktor.server.request.receiveParameters
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import my.example.Database
import my.example.User
import java.io.File

fun Application.configureRouting() {
    val driver = JdbcSqliteDriver("jdbc:sqlite:database.s3db")
   // Database.Schema.create(driver)
    val database = Database(driver)

    routing {
        staticFiles("/images", File("src/main/resources/images"))
        // При первом обращении к корню / сервиса создаётся база данных
        get("/") {
            try {
                call.respondText("API готов к работе")
            } catch (_: Exception) {
                Database.Schema.create(driver)
                call.respondText("База данных успешно создана")
            }
        }

        get("models") {
            val models = database.modelQueries.all().executeAsList()
            call.respond(models)
        }

        get("model/{id}") {
            val id = call.parameters["id"]?.toLongOrNull() ?: return@get
            val model = database.modelQueries.model(id).executeAsOneOrNull()
            if (model != null) call.respond(model)
        }

        get("money/{name}") {
            val name = call.parameters["name"]?.toString() ?: return@get
            val model = database.userQueries.money(name).executeAsOneOrNull()
            if (model != null) call.respond(model)
        }

        get("pass/{name}") {
            val name = call.parameters["name"]?.toString() ?: return@get
            val model = database.userQueries.pass(name).executeAsOneOrNull()
            if (model != null) call.respond(model)
        }

        post("login") {
            val form = call.receiveParameters()
            val name = form["name"] ?: return@post
            val pas1 = form["pass"] ?: return@post
            val pas2 = database.userQueries.pass(name).executeAsOneOrNull()
            if (pas1 == pas2)
                call.respondText("ok")
            else
                call.respond(HttpStatusCode.Forbidden)
        }

        post("fav/{id}") {
            val id = call.parameters["id"]?.toLongOrNull() ?: return@post
            val form = call.receiveParameters()
            val name = form["name"] ?: return@post
            val pas1 = form["pass"] ?: return@post
            val pas2 = database.userQueries.pass(name).executeAsOneOrNull()
            if (pas1 != pas2) return@post
            val fav = database.favQueries.fav(name, id).executeAsOneOrNull()
            if (fav == null)
                database.favQueries.fave(name, id)
            else
                database.favQueries.unfave(name, id)
            call.respond(HttpStatusCode.OK)
        }

        get("faves/{user}") {
            val name = call.parameters["user"] ?: return@get
            val faves = database.favQueries.faves(name).executeAsList()
            if (!faves.isEmpty()) call.respond(faves)
        }

        get("cart/{name}/{id}"){
            val name = call.parameters["name"] ?: return@get
            val id = call.parameters["id"]?.toLongOrNull() ?: return@get
            val cart = database.cartQueries.amount(name, id).executeAsOne()
            call.respond(cart).toString().toIntOrNull()
        }

        post("cart/{id}") {
            val id = call.parameters["id"]?.toLongOrNull() ?: return@post
            val form = call.receiveParameters()
            val amount = form["amount"]?.toLongOrNull() ?: return@post
            val name = form["name"] ?: return@post
            val password = form["pass"] ?: return@post

            // Проверка пароля
            val dbPassword = database.userQueries.pass(name).executeAsOneOrNull()
            if (password != dbPassword) return@post

            val existingCart = database.cartQueries.amount(name, id).executeAsOneOrNull()

            if (existingCart != null) {
                // Если записи нет и amount > 0 - добавляем
                database.cartQueries.remove(name, id)
                if (amount > 0) {
                    database.cartQueries.add(name, id, amount.toLong())
                }
            }else{
                database.cartQueries.add(name, id, amount.toLong())
            }
            call.respond(HttpStatusCode.OK)
        }

        get("cart/{name}"){
            val name = call.parameters["name"].toString()
            val model = database.cartQueries.models(name).executeAsList()
            if (!model.isEmpty()) call.respond(model)
            call.respond(HttpStatusCode.NotFound)
        }

        get("cost/{name}") {
            val name = call.parameters["name"] ?: return@get
            val cost = database.cartQueries.cost(name).executeAsOneOrNull()?.cost?.toLong() ?: 0
            call.respond(cost)
        }

        post("buy"){
            println("kjadncjsouj")
            val form = call.receiveParameters()
            val name = form["name"] ?: return@post
            val password = form["pass"] ?: return@post

            val dbPassword = database.userQueries.pass(name).executeAsOneOrNull()
            if (password != dbPassword) return@post

            val money = database.userQueries.money(name).executeAsOneOrNull() ?: 0
            val totalBuy = database.cartQueries.cost(name).executeAsOneOrNull()?.cost?.toLong() ?: 0
            if (totalBuy <= money){
                database.userQueries.minus(totalBuy, name)
                database.cartQueries.clear(name)
                call.respond(HttpStatusCode.OK)
            } else{
                call.respond(HttpStatusCode.BadRequest)
            }
        }

    }

}
