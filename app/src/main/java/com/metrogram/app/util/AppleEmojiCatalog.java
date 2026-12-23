package com.metrogram.app.util;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ImageSpan;
import android.widget.TextView;
import com.metrogram.app.net.ApiClient;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

public class AppleEmojiCatalog {
    private static final String CDN_BASE = "https://cdn.jsdelivr.net/npm/emoji-datasource-apple@15.0.0/img/apple/64/";
    private static final String PREF_RECENT = "recent_apple_emojis_v1";
    private static final int MAX_RECENT = 42;

    public static final String[] CATEGORY_REP_EMOJIS = {
        "😀", // Emoji & People
        "🐻", // Nature
        "🍔", // Food & Drink
        "⚽", // Activity
        "🚗", // Travel & Places
        "💡", // Objects
        "❤️"  // Symbols & Flags
    };

    public static final String[] CATEGORY_TITLES_RU = {
        "Смайлы и люди", "Природа", "Еда и напитки",
        "Активность", "Путешествия и места", "Предметы", "Символы и флаги"
    };

    public static final String[] CATEGORY_TITLES_EN = {
        "Emoji & People", "Nature", "Food & Drink",
        "Activity", "Travel & Places", "Objects", "Symbols & Flags"
    };

    public static String toAppleUrl(String emoji) {
        if (emoji == null || emoji.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        int i = 0;
        int len = emoji.length();
        while (i < len) {
            int cp = emoji.codePointAt(i);
            i += Character.charCount(cp);
            if (sb.length() > 0) sb.append('-');
            sb.append(String.format(Locale.US, "%04x", cp));
        }
        return CDN_BASE + sb.toString() + ".png";
    }

    private static final String[][] CATEGORIES = {
        // 0: Emoji & People
        {
            "😀","😃","😄","😁","😆","🥹","😅","😂","🤣","🥲","😊","😇","🙂","🙃","😉","😌","😍","🥰","😘","😗",
            "😙","😚","😋","😛","😝","😜","🤪","🤨","🧐","🤓","😎","🥸","🤩","🥳","😏","😒","😞","😔","😟","😕",
            "🙁","☹️","😣","😖","😫","😩","🥺","😢","😭","😤","😠","😡","🤬","🤯","😳","🥵","🥶","😶‍🌫️","😱","😨",
            "😰","😥","😓","🤗","🤔","🫣","🤭","🫢","🫡","🤫","🫠","🤥","😶","🫥","😐","😑","🫨","😬","🙄","😯",
            "😦","😧","😮","😲","🥱","😴","🤤","😪","😮‍💨","😵","😵‍💫","🤐","🥴","🤢","🤮","🤧","😷","🤒","🤕","🤑",
            "🤠","😈","👿","👹","👺","🤡","💩","👻","💀","☠️","👽","👾","🤖","🎃",
            "😺","😸","😹","😻","😼","😽","🙀","😿","😾","🫶",
            "🙌","🤲","👐","👏","🤝","👍","👎","👊","✊","🤛","🤜","🤞","✌️","🫰","🤟","🤘","👌","🤌","🤏","👈",
            "👉","👆","👇","☝️","✋","🤚","🖐️","🖖","👋","🤙","🫲","🫱","💪","🦾","🖕","✍️","🙏","🫵","🦶","🦵",
            "🦿","💄","💋","👄","🫦","🦷","👅","👂","🦻","👃","👣","👁️","👀","🫀","🫁","🧠","🗣️","👤","👥","🫂",
            "👶","👧","🧒","👦","👩","🧑","👨","👩‍🦱","🧑‍🦱","👨‍🦱","👩‍🦰","🧑‍🦰","👨‍🦰","👱‍♀️","👱","👱‍♂️","👩‍🦳","🧑‍🦳","👨‍🦳","👩‍🦲",
            "🧑‍🦲","👨‍🦲","🧔‍♀️","🧔","🧔‍♂️","👵","🧓","👴","👲","👳‍♀️","👳","👳‍♂️","🧕","👮‍♀️","👮","👮‍♂️","👷‍♀️","👷","👷‍♂️","💂‍♀️",
            "💂","💂‍♂️","🕵️‍♀️","🕵️","🕵️‍♂️","👩‍⚕️","🧑‍⚕️","👨‍⚕️","👩‍🌾","🧑‍🌾","👨‍🌾","👩‍🍳","🧑‍🍳","👨‍🍳","👩‍🎓","🧑‍🎓","👨‍🎓","👩‍🎤","🧑‍🎤","👨‍🎤",
            "👩‍🏫","🧑‍🏫","👨‍🏫","👩‍🏭","🧑‍🏭","👨‍🏭","👩‍💻","🧑‍💻","👨‍💻","👩‍💼","🧑‍💼","👨‍💼","👩‍🔧","🧑‍🔧","👨‍🔧","👩‍🔬","🧑‍🔬","👨‍🔬","👩‍🎨","🧑‍🎨",
            "👨‍🎨","👩‍🚒","🧑‍🚒","👨‍🚒","👩‍✈️","🧑‍✈️","👨‍✈️","👩‍🚀","🧑‍🚀","👨‍🚀","👩‍⚖️","🧑‍⚖️","👨‍⚖️","👰‍♀️","👰","👰‍♂️","🤵‍♀️","🤵","🤵‍♂️","👸",
            "🫅","🤴","🥷","🦸‍♀️","🦸","🦸‍♂️","🦹‍♀️","🦹","🦹‍♂️","🤶","🧑‍🎄","🎅","🧙‍♀️","🧙","🧙‍♂️","🧝‍♀️","🧝","🧝‍♂️","🧌","🧛‍♀️",
            "🧛","🧛‍♂️","🧟‍♀️","🧟","🧟‍♂️","🧞‍♀️","🧞","🧞‍♂️","🧜‍♀️","🧜","🧜‍♂️","🧚‍♀️","🧚","🧚‍♂️","👼","🤰","🫄","🫃","🤱","👩‍🍼",
            "🧑‍🍼","👨‍🍼","🙇‍♀️","🙇","🙇‍♂️","💁‍♀️","💁","💁‍♂️","🙅‍♀️","🙅","🙅‍♂️","🙆‍♀️","🙆","🙆‍♂️","🙋‍♀️","🙋","🙋‍♂️","🧏‍♀️","🧏","🧏‍♂️",
            "🤦‍♀️","🤦","🤦‍♂️","🤷‍♀️","🤷","🤷‍♂️","🙎‍♀️","🙎","🙎‍♂️","🙍‍♀️","🙍","🙍‍♂️","💇‍♀️","💇","💇‍♂️","💆‍♀️","💆","💆‍♂️","🧖‍♀️","🧖",
            "🧖‍♂️","💅","🤳","💃","🕺","👯‍♀️","👯","👯‍♂️","🕴️","👩‍🦽","🧑‍🦽","👨‍🦽","👩‍🦼","🧑‍🦼","👨‍🦼","🚶‍♀️","🚶","🚶‍♂️","👩‍🦯","🧑‍🦯",
            "👨‍🦯","🧎‍♀️","🧎","🧎‍♂️","🏃‍♀️","🏃","🏃‍♂️","🧍‍♀️","🧍","🧍‍♂️","👭","👫","👬","👩‍❤️‍👨","👩‍❤️‍👩","👨‍❤️‍👨","👩‍❤️‍💋‍👨","👩‍❤️‍💋‍👩","👨‍❤️‍💋‍👨","🪢",
            "🧶","🧵","🪡","🧥","🥼","🦺","👚","👕","👖","🩲","🩳","👔","👗","👙","🩱","👘","🥻","🩴","🥿","👠",
            "👡","👢","👞","👟","🥾","🧦","🧤","🧣","🎩","🧢","👒","🎓","⛑️","🪖","👑","💍","👝","👛","👜","💼",
            "🎒","🧳","👓","🕶️","🥽","🌂"
        },
        // 1: Nature
        {
            "🐶","🐱","🐭","🐹","🐰","🦊","🐻","🐼","🐻‍❄️","🐨","🐯","🦁","🐮","🐷","🐽","🐸","🐵","🙈","🙉","🙊",
            "🐒","🐔","🐧","🐦","🐤","🐣","🐥","🦆","🦅","🦉","🦇","🐺","🐗","🐴","🦄","🫎","🐝","🪱","🐛","🦋",
            "🐌","🐞","🐜","🪰","🪲","🪳","🦟","🦗","🕷️","🕸️","🦂","🐢","🐍","🦎","🦖","🦕","🐙","🦑","🪼","🦐",
            "🦞","🦀","🐡","🐠","🐟","🐬","🐳","🐋","🦈","🦭","🐊","🐅","🐆","🦓","🦍","🦧","🦣","🐘","🦛","🦏",
            "🐪","🐫","🦒","🦘","🦬","🐃","🐂","🐄","🐎","🐖","🐏","🐑","🦙","🐐","🦌","🐕","🐩","🦮","🐕‍🦺","🐈",
            "🐈‍⬛","🪶","🪽","🐓","🦃","🦤","🦚","🦜","🦢","🦩","🕊️","🐇","🦝","🦨","🦡","🦫","🦦","🦥","🐁","🐀",
            "🐿️","🦔","🐾","🐉","🐲","🌵","🎄","🌲","🌳","🌴","🪵","🌱","🌿","☘️","🍀","🎍","🪴","🎋","🍃","🍂",
            "🍁","🪹","🪺","🍄","🐚","🪸","🪨","🌾","💐","🌷","🌹","🥀","🪻","🪷","🌺","🌸","🌼","🌻","🌞","🌝",
            "🌛","🌜","🌚","🌕","🌖","🌗","🌘","🌑","🌒","🌓","🌔","🌙","🌎","🌍","🌏","🪐","💫","⭐","🌟","✨",
            "⚡","☄️","💥","🔥","🌪️","🌈","☀️","🌤️","⛅","🌥️","☁️","🌦️","🌧️","⛈️","🌩️","🌨️","❄️","☃️","⛄","🌬️",
            "💨","💧","💦","🫧","☔","☂️","🌊","🌫️"
        },
        // 2: Food & Drink
        {
            "🍏","🍎","🍐","🍊","🍋","🍌","🍉","🍇","🍓","🫐","🍈","🍒","🍑","🥭","🍍","🥥","🥝","🍅","🍆","🥑",
            "🫛","🥦","🥬","🥒","🌶️","🫑","🌽","🥕","🫒","🧄","🧅","🥔","🍠","🫚","🥐","🥯","🍞","🥖","🥨","🧀",
            "🥚","🍳","🧈","🥞","🧇","🥓","🥩","🍗","🍖","🦴","🌭","🍔","🍟","🍕","🫓","🥪","🥙","🧆","🌮","🌯",
            "🫔","🥗","🥘","🫕","🥫","🍝","🍜","🍲","🍛","🍣","🍱","🥟","🦪","🍤","🍙","🍚","🍘","🍥","🥠","🥮",
            "🍢","🍡","🍧","🍨","🍦","🥧","🧁","🍰","🎂","🍮","🍭","🍬","🍫","🍿","🍩","🍪","🌰","🥜","🫘","🍯",
            "🥛","🫗","🍼","🫖","☕","🍵","🧃","🥤","🧋","🍶","🍺","🍻","🥂","🍷","🥃","🍸","🍹","🧉","🍾","🧊",
            "🥄","🍴","🍽️","🥣","🥡","🥢","🧂"
        },
        // 3: Activity
        {
            "⚽","🏀","🏈","⚾","🥎","🎾","🏐","🏉","🥏","🎱","🪀","🏓","🏸","🏒","🏑","🥍","🏏","🪃","🥅","⛳",
            "🪁","🛝","🏹","🎣","🤿","🥊","🥋","🎽","🛹","🛼","🛷","⛸️","🥌","🎿","⛷️","🏂","🪂","🏋️‍♀️","🏋️","🏋️‍♂️",
            "🤼‍♀️","🤼","🤼‍♂️","🤸‍♀️","🤸","🤸‍♂️","⛹️‍♀️","⛹️","⛹️‍♂️","🤺","🤾‍♀️","🤾","🤾‍♂️","🏌️‍♀️","🏌️","🏌️‍♂️","🏇","🧘‍♀️","🧘","🧘‍♂️",
            "🏄‍♀️","🏄","🏄‍♂️","🏊‍♀️","🏊","🏊‍♂️","🤽‍♀️","🤽","🤽‍♂️","🚣‍♀️","🚣","🚣‍♂️","🧗‍♀️","🧗","🧗‍♂️","🚵‍♀️","🚵","🚵‍♂️","🚴‍♀️","🚴",
            "🚴‍♂️","🏆","🥇","🥈","🥉","🏅","🎖️","🏵️","🎗️","🎫","🎟️","🎪","🤹‍♀️","🤹","🤹‍♂️","🎭","🩰","🎨","🎬","🎤",
            "🎧","🎼","🎹","🥁","🪘","🎷","🎺","🪗","🎸","🪕","🎻","🪈","🎲","♟️","🎯","🎳","🎮","🎰","🧩"
        },
        // 4: Travel & Places
        {
            "🚗","🚕","🚙","🚌","🚎","🏎️","🚓","🚑","🚒","🚐","🛻","🚚","🚛","🚜","🦯","🦽","🦼","🛴","🚲","🛵",
            "🏍️","🛺","🛞","🚨","🚔","🚍","🚘","🚖","🚡","🚠","🚟","🚃","🚋","🚞","🚝","🚄","🚅","🚈","🚂","🚆",
            "🚇","🚊","🚉","✈️","🛫","🛬","🛩️","💺","🛰️","🚀","🛸","🚁","🛶","⛵","🚤","🛥️","🛳️","⛴️","🚢","⚓",
            "🪝","⛽","🚧","🚦","🚥","🚏","🗺️","🗿","🗽","🗼","🏰","🏯","🏟️","🎡","🎢","🎠","⛲","⛱️","🏖️","🏝️",
            "🏜️","🌋","⛰️","🏔️","🗻","🏕️","⛺","🛖","🏠","🏡","🏘️","🏚️","🏗️","🏭","🏢","🏬","🏣","🏤","🏥","🏦",
            "🏨","🏪","🏫","🏩","💒","🏛️","⛪","🕌","🕍","🛕","🕋","⛩️","🛤️","🛣️","🗾","🎑","🏞️","🌅","🌄","🌠",
            "🎇","🎆","🌇","🌆","🏙️","🌃","🌌","🌉","🌁"
        },
        // 5: Objects
        {
            "⌚","📱","📲","💻","⌨️","🖥️","🖨️","🖱️","🖲️","🕹️","🗜️","💽","💾","💿","📀","📼","📷","📸","📹","🎥",
            "📽️","🎞️","📞","☎️","📟","📠","📺","📻","🎙️","🎚️","🎛️","🧭","⏱️","⏲️","⏰","🕰️","⌛","⏳","📡","🔋",
            "🪫","🔌","💡","🔦","🕯️","🪔","🧯","🛢️","💸","💵","💴","💶","💷","🪙","💰","💳","🪪","💎","⚖️","🪜",
            "🧰","🪛","🔧","🔨","⚒️","🛠️","⛏️","🪚","🔩","⚙️","🪤","🧱","⛓️","🧲","🔫","💣","🧨","🪓","🔪","🗡️",
            "⚔️","🛡️","🚬","⚰️","🪦","⚱️","🏺","🔮","📿","🧿","💈","⚗️","🔭","🔬","🕳️","🩹","🩺","💊","💉","🩸",
            "🧬","🦠","🧫","🧪","🌡️","🧹","🪠","🧺","🧻","🚽","🚰","🚿","🛁","🛀","🧼","🪥","🪒","🧽","🪣","🧴",
            "🛎️","🔑","🗝️","🚪","🪑","🛋️","🛏️","🛌","🧸","🪆","🖼️","🪞","🪟","🛍️","🛒","🎁","🎈","🎏","🎀","🪄",
            "🪅","🎊","🎉","🎎","🏮","🎐","🧧","✉️","📩","📨","📧","💌","📥","📤","📦","🏷️","🪧","📪","📫","📬",
            "📭","📮","📯","📜","📃","📄","📑","🧾","📊","📈","📉","🗒️","🗓️","📆","📅","🗑️","📇","🗃️","🗳️","🗄️",
            "📋","📁","📂","🗂️","🗞️","📰","📓","📔","📒","📕","📗","📘","📙","📚","📖","🔖","🧷","🔗","📎","🖇️",
            "📐","📏","🧮","📌","📍","✂️","🖊️","🖋️","✒️","🖌️","🖍️","📝","✏️","🔍","🔎","🔏","🔐","🔒","🔓"
        },
        // 6: Symbols & Flags
        {
            "🩷","❤️","🧡","💛","💚","🩵","💙","💜","🖤","🩶","🤍","🤎","💔","❤️‍🔥","❤️‍🩹","❣️","💕","💞","💓","💗",
            "💖","💘","💝","💟","☮️","✝️","☪️","🕉️","☸️","✡️","🔯","🕎","☯️","☦️","🛐","⛎","♈","♉","♊","♋",
            "♌","♍","♎","♏","♐","♑","♒","♓","🆔","⚛️","🉑","☢️","☣️","📴","📳","🈶","🈚","🈸","🈺","🈷️",
            "✴️","🆚","💮","🉐","㊙️","㊗️","🈴","🈵","🈹","🈲","🅰️","🅱️","🆎","🆑","🅾️","🆘","❌","⭕","🛑","⛔",
            "📛","🚫","💯","💢","♨️","🚷","🚯","🚳","🚱","🔞","📵","🚭","❗","❕","❓","❔","‼️","⁉️","🔅","🔆",
            "〽️","⚠️","🚸","🔱","⚜️","🔰","♻️","✅","🈯","💹","❇️","✳️","❎","🌐","💠","Ⓜ️","🌀","💤","🏧","🚾",
            "♿","🅿️","🛗","🈳","🈂️","🛂","🛃","🛄","🛅","🚹","🚺","🚼","⚧️","🚻","🚮","🎦","📶","🛜","🈁","🔣",
            "ℹ️","🔤","🔡","🔠","🆖","🆗","🆙","🆒","🆕","🆓","0️⃣","1️⃣","2️⃣","3️⃣","4️⃣","5️⃣","6️⃣","7️⃣","8️⃣","9️⃣",
            "🔟","🔢","#️⃣","*️⃣","⏏️","▶️","⏸️","⏯️","⏹️","⏺️","⏭️","⏮️","⏩","⏪","⏫","⏬","◀️","🔼","🔽","➡️",
            "⬅️","⬆️","⬇️","↗️","↘️","↙️","↖️","↕️","↔️","↪️","↩️","⤴️","⤵️","🔀","🔁","🔂","🔄","🔃","🎵","🎶",
            "➕","➖","➗","✖️","♾️","💲","💱","™️","©️","®️","〰️","➰","➿","🔚","🔙","🔛","🔝","🔜","✔️","☑️",
            "🔘","🔴","🟠","🟡","🟢","🔵","🟣","⚫","⚪","🟤","🔺","🔻","🔸","🔹","🔶","🔷","🔳","🔲","▪️","▫️",
            "◾","◽","◼️","◻️","🟥","🟧","🟨","🟩","🟦","🟪","⬛","⬜","🟫","🔈","🔇","🔉","🔊","🔔","🔕","📣",
            "📢","💬","💭","🗯️","♠️","♣️","♥️","♦️","🃏","🎴","🀄","🕐","🕑","🕒","🕓","🕔","🕕","🕖","🕗","🕘",
            "🕙","🕚","🕛","🏳️","🏴","🏴‍☠️","🏁","🚩","🏳️‍🌈","🏳️‍⚧️","🇺🇳",
            "🇦🇫","🇦🇽","🇦🇱","🇩🇿","🇦🇸","🇦🇩","🇦🇴","🇦🇮","🇦🇶","🇦🇬","🇦🇷","🇦🇲","🇦🇼","🇦🇺","🇦🇹","🇦🇿","🇧🇸","🇧🇭","🇧🇩","🇧🇧",
            "🇧🇾","🇧🇪","🇧🇿","🇧🇯","🇧🇲","🇧🇹","🇧🇴","🇧🇦","🇧🇼","🇧🇷","🇮🇴","🇻🇬","🇧🇳","🇧🇬","🇧🇫","🇧🇮","🇰🇭","🇨🇲","🇨🇦","🇮🇨",
            "🇨🇻","🇧🇶","🇰🇾","🇨🇫","🇹🇩","🇨🇱","🇨🇳","🇨🇽","🇨🇨","🇨🇴","🇰🇲","🇨🇬","🇨🇩","🇨🇰","🇨🇷","🇨🇮","🇭🇷","🇨🇺","🇨🇼","🇨🇾",
            "🇨🇿","🇩🇰","🇩🇯","🇩🇲","🇩🇴","🇪🇨","🇪🇬","🇸🇻","🇬🇶","🇪🇷","🇪🇪","🇸🇿","🇪🇹","🇪🇺","🇫🇰","🇫🇴","🇫🇯","🇫🇮","🇫🇷","🇬🇫",
            "🇵🇫","🇹🇫","🇬🇦","🇬🇲","🇬🇪","🇩🇪","🇬🇭","🇬🇮","🇬🇷","🇬🇱","🇬🇩","🇬🇵","🇬🇺","🇬🇹","🇬🇬","🇬🇳","🇬🇼","🇬🇾","🇭🇹","🇭🇳",
            "🇭🇰","🇭🇺","🇮🇸","🇮🇳","🇮🇩","🇮🇷","🇮🇶","🇮🇪","🇮🇲","🇮🇱","🇮🇹","🇯🇲","🇯🇵","🎌","🇯🇪","🇯🇴","🇰🇿","🇰🇪","🇰🇮","🇽🇰",
            "🇰🇼","🇰🇬","🇱🇦","🇱🇻","🇱🇧","🇱🇸","🇱🇷","🇱🇾","🇱🇮","🇱🇹","🇱🇺","🇲🇴","🇲🇬","🇲🇼","🇲🇾","🇲🇻","🇲🇱","🇲🇹","🇲🇭","🇲🇶",
            "🇲🇷","🇲🇺","🇾🇹","🇲🇽","🇫🇲","🇲🇩","🇲🇨","🇲🇳","🇲🇪","🇲🇸","🇲🇦","🇲🇿","🇲🇲","🇳🇦","🇳🇷","🇳🇵","🇳🇱","🇳🇨","🇳🇿","🇳🇮",
            "🇳🇪","🇳🇬","🇳🇺","🇳🇫","🇰🇵","🇲🇰","🇲🇵","🇳🇴","🇴🇲","🇵🇰","🇵🇼","🇵🇸","🇵🇦","🇵🇬","🇵🇾","🇵🇪","🇵🇭","🇵🇳","🇵🇱","🇵🇹",
            "🇵🇷","🇶🇦","🇷🇪","🇷🇴","🇷🇺","🇷🇼","🇼🇸","🇸🇲","🇸🇹","🇸🇦","🇸🇳","🇷🇸","🇸🇨","🇸🇱","🇸🇬","🇸🇽","🇸🇰","🇸🇮","🇬🇸","🇸🇧",
            "🇸🇴","🇿🇦","🇰🇷","🇸🇸","🇪🇸","🇱🇰","🇧🇱","🇸🇭","🇰🇳","🇱🇨","🇵🇲","🇻🇨","🇸🇩","🇸🇷","🇸🇪","🇨🇭","🇸🇾","🇹🇼","🇹🇯","🇹🇿",
            "🇹🇭","🇹🇱","🇹🇬","🇹🇰","🇹🇴","🇹🇹","🇹🇳","🇹🇷","🇹🇲","🇹🇨","🇹🇻","🇻🇮","🇺🇬","🇺🇦","🇦🇪","🇬🇧","🏴󠁧󠁢󠁥󠁮󠁧󠁿","🏴󠁧󠁢󠁳󠁣󠁴󠁿","🏴󠁧󠁢󠁷󠁬󠁳󠁿","🇺🇸",
            "🇺🇾","🇺🇿","🇻🇺","🇻🇦","🇻🇪","🇻🇳","🇼🇫","🇪🇭","🇾🇪","🇿🇲","🇿🇼"
        }
    };

    private static final Set<String> KNOWN_EMOJIS = new HashSet<>();
    private static int MAX_EMOJI_LEN = 12;
    private static final WeakHashMap<TextView, String> LAST_SPAN_TEXT = new WeakHashMap<>();

    static {
        for (String[] cat : CATEGORIES) {
            for (String em : cat) {
                KNOWN_EMOJIS.add(em);
                if (em.length() > MAX_EMOJI_LEN) MAX_EMOJI_LEN = em.length();
            }
        }
        for (String em : CATEGORY_REP_EMOJIS) {
            KNOWN_EMOJIS.add(em);
            if (em.length() > MAX_EMOJI_LEN) MAX_EMOJI_LEN = em.length();
        }
        KNOWN_EMOJIS.add("🕒");
    }

    private static boolean isEmojiBaseCp(int cp) {
        if (cp >= 0x1F000) return true;
        if (cp >= 0x2600 && cp <= 0x27BF) return true;
        switch (cp) {
            case 0x231A: case 0x231B: case 0x2328: case 0x23CF:
            case 0x23E9: case 0x23EA: case 0x23EB: case 0x23EC:
            case 0x23ED: case 0x23EE: case 0x23EF: case 0x23F0:
            case 0x23F1: case 0x23F2: case 0x23F3: case 0x23F8:
            case 0x23F9: case 0x23FA: case 0x24C2:
            case 0x25AA: case 0x25AB: case 0x25B6: case 0x25C0:
            case 0x25FB: case 0x25FC: case 0x25FD: case 0x25FE:
            case 0x2B05: case 0x2B06: case 0x2B07: case 0x2B1B:
            case 0x2B1C: case 0x2B50: case 0x2B55:
            case 0x3030: case 0x303D: case 0x3297: case 0x3299:
            case 0x00A9: case 0x00AE: case 0x203C: case 0x2049:
            case 0x2122: case 0x2139: case 0x2194: case 0x2195:
            case 0x2196: case 0x2197: case 0x2198: case 0x2199:
            case 0x21A9: case 0x21AA:
                return true;
            default:
                return false;
        }
    }

    public static int nextEmojiEnd(CharSequence s, int start) {
        if (s == null || start < 0 || start >= s.length()) return -1;
        char firstCh = s.charAt(start);
        if (firstCh < 0x2000 && firstCh != '#' && firstCh != '*' && (firstCh < '0' || firstCh > '9') && firstCh != 0x00A9 && firstCh != 0x00AE) {
            return -1;
        }
        int maxEnd = Math.min(s.length(), start + MAX_EMOJI_LEN);
        for (int end = maxEnd; end > start; end--) {
            String sub = s.subSequence(start, end).toString();
            if (KNOWN_EMOJIS.contains(sub)) return end;
        }
        int cp = Character.codePointAt(s, start);
        int len = Character.charCount(cp);
        int end = start + len;
        if (cp >= 0x1F1E6 && cp <= 0x1F1FF && end < s.length()) {
            int cp2 = Character.codePointAt(s, end);
            if (cp2 >= 0x1F1E6 && cp2 <= 0x1F1FF) {
                return end + Character.charCount(cp2);
            }
        }
        if ((firstCh == '#' || firstCh == '*' || (firstCh >= '0' && firstCh <= '9')) && end < s.length()) {
            int p = end;
            if (s.charAt(p) == '\uFE0F') p++;
            if (p < s.length() && s.charAt(p) == '\u20E3') return p + 1;
            return -1;
        }
        if (isEmojiBaseCp(cp)) {
            while (end < s.length()) {
                int ncp = Character.codePointAt(s, end);
                if (ncp == 0xFE0F || (ncp >= 0x1F3FB && ncp <= 0x1F3FF)) {
                    end += Character.charCount(ncp);
                } else if (ncp == 0x200D && end + 1 < s.length()) {
                    end++;
                    int jcp = Character.codePointAt(s, end);
                    end += Character.charCount(jcp);
                } else {
                    break;
                }
            }
            return end;
        }
        return -1;
    }

    public static boolean hasAnyEmoji(CharSequence s) {
        if (s == null || s.length() == 0) return false;
        int i = 0;
        while (i < s.length()) {
            if (nextEmojiEnd(s, i) > i) return true;
            int cp = Character.codePointAt(s, i);
            i += Character.charCount(cp);
        }
        return false;
    }

    public static String resolveEmojiUrl(String emoji, Map<String, String> tgMap) {
        if (emoji == null || emoji.isEmpty()) return "";
        if (tgMap != null) {
            String u = tgMap.get(emoji);
            if (u == null || u.isEmpty()) u = tgMap.get(emoji.replace("\uFE0F", ""));
            if (u != null && !u.isEmpty()) return u;
        }
        return toAppleUrl(emoji);
    }

    public static void applyEmojiSpans(final Context ctx, final TextView tv, final CharSequence srcText, final int emPx, final Map<String, String> tgMap) {
        if (tv == null) return;
        if (srcText == null || srcText.length() == 0 || !hasAnyEmoji(srcText)) {
            LAST_SPAN_TEXT.remove(tv);
            tv.setText(srcText == null ? "" : srcText);
            return;
        }
        final String textKey = srcText.toString();
        LAST_SPAN_TEXT.put(tv, textKey);
        SpannableStringBuilder ssb = new SpannableStringBuilder(srcText);
        int i = 0;
        while (i < ssb.length()) {
            int end = nextEmojiEnd(ssb, i);
            if (end > i) {
                String sub = ssb.subSequence(i, end).toString();
                String url = resolveEmojiUrl(sub, tgMap);
                if (!url.isEmpty()) {
                    boolean isTgs = url.startsWith("tgs:");
                    final String realUrl = isTgs ? url.substring(4) : url;
                    final String cKey = isTgs ? ("tgs_frame_" + realUrl) : realUrl;
                    Bitmap bmp = DiskCacheManager.get(ctx).getMem(cKey);
                    if (bmp == null && !isTgs && realUrl.contains("-fe0f")) {
                        bmp = DiskCacheManager.get(ctx).getMem(realUrl.replace("-fe0f", ""));
                    }
                    if (bmp != null) {
                        BitmapDrawable bd = new BitmapDrawable(ctx.getResources(), bmp);
                        bd.setBounds(0, 0, emPx, emPx);
                        ssb.setSpan(new ImageSpan(bd, ImageSpan.ALIGN_BOTTOM), i, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    } else if (!isTgs) {
                        ColorDrawable ph = new ColorDrawable(0x00000000);
                        ph.setBounds(0, 0, emPx, emPx);
                        ssb.setSpan(new ImageSpan(ph, ImageSpan.ALIGN_BOTTOM), i, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                        ApiClient.loadImage(ctx, realUrl, true, loaded -> {
                            if (loaded != null) {
                                if (textKey.equals(LAST_SPAN_TEXT.get(tv))) {
                                    tv.post(() -> {
                                        if (textKey.equals(LAST_SPAN_TEXT.get(tv))) applyEmojiSpans(ctx, tv, srcText, emPx, tgMap);
                                    });
                                }
                            } else if (realUrl.contains("-fe0f")) {
                                ApiClient.loadImage(ctx, realUrl.replace("-fe0f", ""), true, loaded2 -> {
                                    if (loaded2 != null && textKey.equals(LAST_SPAN_TEXT.get(tv))) {
                                        tv.post(() -> {
                                            if (textKey.equals(LAST_SPAN_TEXT.get(tv))) applyEmojiSpans(ctx, tv, srcText, emPx, tgMap);
                                        });
                                    }
                                });
                            }
                        });
                    }
                }
                i = end;
            } else {
                int cp = Character.codePointAt(ssb, i);
                i += Character.charCount(cp);
            }
        }
        tv.setText(ssb);
    }

    public static List<String> getRecent(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences("metrogram_prefs", Context.MODE_PRIVATE);
        String raw = sp.getString(PREF_RECENT, "");
        List<String> list = new ArrayList<>();
        if (raw != null && !raw.isEmpty()) {
            try {
                JSONArray arr = new JSONArray(raw);
                for (int i = 0; i < arr.length(); i++) {
                    String s = arr.optString(i, "");
                    if (!s.isEmpty()) list.add(s);
                }
            } catch (Exception ignored) {}
        }
        if (list.isEmpty()) {
            list.addAll(Arrays.asList("😂","😘","❤️","😍","😊","😁","👍","😔","😭","😉","😳","😜","🔥","🥳","🙏","💀","🤡","💯","🤝","✨"));
        }
        return list;
    }

    public static void addRecent(Context ctx, String emoji) {
        if (emoji == null || emoji.isEmpty()) return;
        List<String> cur = new ArrayList<>(getRecent(ctx));
        cur.remove(emoji);
        cur.add(0, emoji);
        while (cur.size() > MAX_RECENT) cur.remove(cur.size() - 1);
        JSONArray arr = new JSONArray();
        for (String s : cur) arr.put(s);
        ctx.getSharedPreferences("metrogram_prefs", Context.MODE_PRIVATE)
            .edit().putString(PREF_RECENT, arr.toString()).apply();
    }

    public static JSONArray buildStandardPacks(Context ctx, boolean isEn) {
        JSONArray out = new JSONArray();
        try {
            JSONObject rec = new JSONObject();
            rec.put("id", "apple_recent");
            rec.put("title", isEn ? "Frequently Used" : "Часто используемые");
            rec.put("thumb", toAppleUrl("🕒"));
            rec.put("is_recent", true);
            JSONArray recItems = new JSONArray();
            for (String em : getRecent(ctx)) {
                recItems.put(new JSONObject().put("emoji", em).put("thumb", toAppleUrl(em)));
            }
            rec.put("items", recItems);
            out.put(rec);

            for (int i = 0; i < CATEGORIES.length; i++) {
                JSONObject pk = new JSONObject();
                pk.put("id", "apple_cat_" + i);
                pk.put("title", isEn ? CATEGORY_TITLES_EN[i] : CATEGORY_TITLES_RU[i]);
                pk.put("thumb", toAppleUrl(CATEGORY_REP_EMOJIS[i]));
                JSONArray items = new JSONArray();
                for (String em : CATEGORIES[i]) {
                    items.put(new JSONObject().put("emoji", em).put("thumb", toAppleUrl(em)));
                }
                pk.put("items", items);
                out.put(pk);
            }
        } catch (Exception ignored) {}
        return out;
    }
}
