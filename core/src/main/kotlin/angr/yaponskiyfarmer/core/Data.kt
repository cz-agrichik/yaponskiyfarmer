package angr.yaponskiyfarmer.core

/** The data files, core/src/main/resources. Everything about Japanese itself lives there, not in the code; how each file is written is said at its top. */
internal object Data {
    fun text(path: String): String = Data::class.java.getResourceAsStream("/$path")!!.use { it.readBytes().toString(Charsets.UTF_8) }
    /** The lines without the remarks («#») and the empty ones. */
    fun lines(path: String): List<String> = text(path).lines().map { it.trim() }.filter { it.isNotEmpty() && (!it.startsWith("#") || it.startsWith("## ")) }
    /** The same by sections: «## name». */
    fun sections(path: String): Map<String, List<String>> {
        val out = LinkedHashMap<String, ArrayList<String>>()
        for (l in lines(path)) if (l.startsWith("## ")) out[l.drop(3)] = ArrayList() else out.values.last() += l
        return out
    }
}
