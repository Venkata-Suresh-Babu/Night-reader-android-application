package org.nightreader.app;
import java.util.*;

/** Compact starter glossary. This is a local word lookup, not general machine translation. */
final class OfflineWords {
    static final Map<String,String[]> WORDS=new TreeMap<>();
    static {
        add("analysis","Detailed examination of information or evidence.","विश्लेषण","విశ్లేషణ");
        add("algorithm","A sequence of steps used to solve a problem.","कलनविधि","అల్గోరిథం");
        add("application","A program or practical use of a method.","अनुप्रयोग","అనువర్తనం");
        add("book","A collection of written or printed pages.","किताब","పుస్తకం");
        add("chapter","A main section of a book.","अध्याय","అధ్యాయం");
        add("color","The visual quality of light, such as red or blue.","रंग","రంగు");
        add("colour","The visual quality of light, such as red or blue.","रंग","రంగు");
        add("computer","An electronic device for processing information.","कंप्यूटर","కంప్యూటర్");
        add("data","Facts or measurements used as information.","आँकड़े","దత్తాంశం");
        add("dark","With little or no light.","अँधेरा","చీకటి");
        add("document","A written or digital record.","दस्तावेज़","పత్రం");
        add("education","The process of teaching and learning.","शिक्षा","విద్య");
        add("example","A particular instance used to illustrate an idea.","उदाहरण","ఉదాహరణ");
        add("graph","A visual representation of relationships between values.","आलेख","గ్రాఫ్");
        add("image","A picture or visual representation.","चित्र","చిత్రం");
        add("information","Knowledge communicated through facts or messages.","जानकारी","సమాచారం");
        add("language","A system of communication using words and symbols.","भाषा","భాష");
        add("learning","The process of gaining knowledge or skills.","सीखना","అభ్యాసం");
        add("light","Visible energy that enables sight.","प्रकाश","వెలుతురు");
        add("model","A simplified representation of a system.","प्रतिरूप","నమూనా");
        add("night","The period of darkness between sunset and sunrise.","रात","రాత్రి");
        add("page","One side of a sheet or digital document.","पृष्ठ","పేజీ");
        add("paper","Material used for writing or printing.","कागज़","కాగితం");
        add("process","A series of actions leading to a result.","प्रक्रिया","ప్రక్రియ");
        add("reader","A person or application that reads written material.","पाठक","పాఠకుడు");
        add("report","An account of findings or events.","रिपोर्ट","నివేదిక");
        add("research","Systematic investigation to discover knowledge.","शोध","పరిశోధన");
        add("science","Systematic study of the natural world.","विज्ञान","విజ్ఞానం");
        add("search","To look for something.","खोज","వెతకడం");
        add("statistics","Methods for collecting and analysing numerical data.","सांख्यिकी","గణాంకాలు");
        add("text","Written or printed words.","पाठ","పాఠ్యం");
        add("time","A measured duration or sequence of events.","समय","సమయం");
        add("water","A clear liquid essential to life.","पानी","నీరు");
        add("work","Activity performed to achieve a result.","काम","పని");
    }
    static void add(String key,String def,String hindi,String telugu){WORDS.put(key,new String[]{def,hindi,telugu});}
    static String lookup(String input){String q=input.toLowerCase(Locale.ROOT).trim().replaceAll("[^a-z]","");String[] w=WORDS.get(q);return w==null?"Not in the bundled starter glossary. No online lookup is performed.":w[0]+"\n\nHindi · "+w[1]+"\nTelugu · "+w[2];}
}
