package io.github.soclear.oneuix.hook

internal class GosCategoryBatch(private val categoryResponse: Class<*>) {
    private val getName = categoryResponse.getMethod("getPkgName")
    private val getType = categoryResponse.getMethod("getPkgType")
    private val constructor = categoryResponse.getConstructor(String::class.java, String::class.java)

    fun preserveGames(responses: List<*>, explicitGames: Set<String>): List<*> {
        if (explicitGames.isEmpty()) return responses
        return responses.map { response ->
            if (!categoryResponse.isInstance(response)) return@map response
            val pkg = getName.invoke(response) as? String
            if (pkg in explicitGames && getType.invoke(response) != "game") {
                constructor.newInstance(pkg, "game")
            } else {
                response
            }
        }
    }
}
