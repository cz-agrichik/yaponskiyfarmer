package angr.yaponskiyfarmer.core

/** The data files, core/src/main/resources. Everything about Japanese itself lives there, not in the code; how each file is written is said at its top. */
internal object Data {
    fun text(path: String): String = Data::class.java.getResourceAsStream("/$path")!!.use { it.readBytes().toString(Charsets.UTF_8) }
    /** The lines without the remarks («#») and the empty ones. */
    fun lines(path: String): List<String> = clean(text(path))
    fun clean(text: String): List<String> = text.lines().map { it.trim() }.filter { it.isNotEmpty() && (!it.startsWith("#") || it.startsWith("## ")) }
    /** The same by sections: «## name». */
    fun sections(path: String): Map<String, List<String>> {
        val out = LinkedHashMap<String, ArrayList<String>>()
        for (l in lines(path)) if (l.startsWith("## ")) out[l.drop(3)] = ArrayList() else out.values.last() += l
        return out
    }
}

/**
 * What depends on the language the player speaks: the lessons and what they open, the translations of the patterns. Each language has a folder of its own, resources/ru,
 * and the sets of lessons may differ: a sound that is a trouble for one is at home in the other (docs/PLAN.md, «Другой язык»). Nothing outside this folder names a lesson.
 */
internal object Tongue {
    var code = "ru"
    /** Where the texts come from; the tests put another language here. */
    var read: (String) -> String = Data::text
    private val kept = HashMap<String, Any>()
    fun text(path: String) = read("$code/$path")
    fun lines(path: String) = Data.clean(text(path))
    /** Read once for each language. */
    @Suppress("UNCHECKED_CAST")
    fun <T : Any> keep(name: String, make: () -> T): T = synchronized(kept) { val k = "$code $name"; (kept[k] ?: make().also { kept[k] = it }) as T }
}
