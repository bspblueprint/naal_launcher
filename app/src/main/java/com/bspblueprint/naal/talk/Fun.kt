package com.bspblueprint.naal.talk

import java.time.LocalDateTime

/** The boy's jokes, riddles and songs. All of them were written for Naal. */
object Fun {
    class Riddle(val ta: String, val taAnswer: String, val en: String, val enAnswer: String)

    /** In Tamil and in English. */
    val jokes = listOf(
        "என் கடிகாரம் தினமும் ஓடுகிறது. ஆனால் ஒரு நாள் கூட பரிசு வாங்கியதில்லை!" to "My clock runs all day, every day. It still hasn’t won a single race!",
        "தேங்காய் ஏன் மரத்தின் உச்சியில் இருக்கிறது தெரியுமா? கீழே இருந்தால் சட்னி ஆகிவிடுவோம் என்ற பயம்தான்!" to "Why does the coconut live at the top of the tree? It heard what happens to coconuts in the kitchen!",
        "புத்தகத்தைத் தலையணைக்குக் கீழே வைத்துத் தூங்கினேன். காலையில் பார்த்தால், தலையணைக்குத்தான் எல்லாம் தெரிந்திருக்கிறது!" to "I slept with my book under the pillow. In the morning, only the pillow knew the answers!",
        "குடை ஏன் எப்போதும் கோபமாக இருக்கிறது? மழை வந்தால் மட்டும்தான் அதை நினைக்கிறோம்!" to "Why is the umbrella always upset? We only remember it when it rains!",
        "என் செருப்பு இரண்டும் நல்ல நண்பர்கள். ஒன்று தொலைந்தால், மற்றதும் வேலைக்கு வராது!" to "My two slippers are best friends. If one gets lost, the other stops coming to work too!",
        "இட்லி சாம்பாரிடம் சொன்னது. உன்னைப் பார்த்தாலே நான் உருகிவிடுகிறேன்!" to "The idli said to the sambar: every time we meet, I go all soft!",
        "தாத்தாவிடம் கேட்டேன், உங்கள் மூக்குக் கண்ணாடி எங்கே? அவர் சொன்னார், கண்ணாடி இல்லாமல் எப்படித் தேடுவது!" to "I asked thatha where his glasses were. He said, how can I look for them without my glasses!",
        "மின்விசிறி ஏன் நாள் முழுதும் சுற்றுகிறது? வெளியே போகும் வழி இன்னும் தெரியவில்லை!" to "Why does the ceiling fan go round and round all day? It still hasn’t found the door!",
    )

    val riddles = listOf(
        Riddle("கூடவே வருவேன், ஆனால் பேச மாட்டேன். வெயிலில் வருவேன், இருட்டில் மறைவேன். நான் யார்?", "நிழல்!", "I walk with you but never talk. The sun brings me, and the dark takes me away. Who am I?", "Your shadow!"),
        Riddle("எனக்குப் பற்கள் உண்டு, ஆனால் கடிக்க மாட்டேன். தினமும் உன் தலையில் நடப்பேன். நான் யார்?", "சீப்பு!", "I have many teeth but I never bite. Every morning I walk over your head. Who am I?", "A comb!"),
        Riddle("பகலில் தூங்குவேன், இரவில் விழிப்பேன். சுவரில் ஒரு தட்டு தட்டினால், வீடே சிரிக்கும். நான் யார்?", "விளக்கு!", "I sleep by day and wake at night. One tap on the wall, and the whole house smiles. Who am I?", "A lamp!"),
        Riddle("வெளியே பச்சை, உள்ளே சிவப்பு, நடுவில் கறுப்பு மணிகள். கோடையில் எல்லோருக்கும் நண்பன். நான் யார்?", "தர்பூசணி!", "Green outside, red inside, with little black beads. In summer I’m everyone’s friend. Who am I?", "A watermelon!"),
        Riddle("வானத்தில் பஞ்சு மூட்டை நான். கனம் தாங்காமல் அழுதால், நீ நனைவாய். நான் யார்?", "மேகம்!", "I’m a bag of cotton in the sky. When I get too heavy I cry, and you get wet. Who am I?", "A cloud!"),
        Riddle("வயிற்றில் தண்ணீர், தலையில் குடுமி, உடம்பெல்லாம் நார். நான் யார்?", "தேங்காய்!", "Water in my belly, a tuft on my head, and fibre all over me. Who am I?", "A coconut!"),
        Riddle("நாள் முழுதும் கைகளை ஆட்டுவேன். யாரும் பதில் வணக்கம் சொல்வதில்லை. நான் யார்?", "கடிகாரம்!", "I move my hands all day long, and nobody waves back. Who am I?", "A clock!"),
        Riddle("கதவே இல்லாத வெள்ளை வீடு. உள்ளே ஒரு மஞ்சள் ராஜா. நான் யார்?", "முட்டை!", "A white house with no door, and a yellow king inside. What am I?", "An egg!"),
    )

    /** Sung in Tamil whichever language he is asked in; each line was sung for Naal. */
    val songs = listOf(
        listOf("மழையே மழையே வா வா!", "மண்ணின் வாசம் தா தா!", "குட்டிக் குடையில் நான் வருவேன்!", "கூடவே ஆடலாம் வா வா!"),
        listOf("சின்னச் சின்ன ரயில் வண்டி!", "சீட்டி அடிக்குது கேளு!", "ஜன்னல் ஓரம் நான் உட்கார்ந்தால்!", "ஊரே நகருது பாரு!"),
    )

    /** The next one each time, and another first one each day. */
    private var turn = 0
    fun <T> next(list: List<T>, now: LocalDateTime): T = list[Math.floorMod(now.toLocalDate().toEpochDay() * 3 + turn++, list.size.toLong()).toInt()]
}
