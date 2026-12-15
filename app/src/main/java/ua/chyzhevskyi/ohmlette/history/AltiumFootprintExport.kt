package ua.chyzhevskyi.ohmlette.history

import java.math.BigDecimal
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.*

data class CopperPad(val number:String,val shape:String,val x:Double,val y:Double,val width:Double,val height:Double,val rotation:Double,val drill:Double)

/** Offline export, no executable content from the PDF/AI is included. */
object AltiumFootprintExport {
    private fun n(v:Double)=BigDecimal.valueOf(if(v==0.0) 0.0 else v).stripTrailingZeros().toPlainString()
    private fun q(s:String)="'"+s.replace("'","''")+"'"
    fun fileName(part:String)=part.replace(Regex("[^A-Za-z0-9_-]"),"_").take(80).ifBlank {"Ohmlette"}
    fun validate(pads:List<CopperPad>) {
        require(pads.size in 1..256) {"Немає падів для експорту"}
        require(pads.map {it.number}.toSet().size==pads.size) {"Повторні номери падів"}
        pads.forEach {p->
            require(p.number.matches(Regex("[A-Za-z0-9_+.-]{1,32}"))) {"Номер пада має містити латинські літери, цифри або _ + . -"}
            require(p.shape in listOf("rect","oval","circle")) {"Невідома форма пада"}
            require(listOf(p.x,p.y,p.width,p.height,p.rotation,p.drill).all {it.isFinite() && abs(it)<=1000}) {"Некоректні координати"}
            require(p.width>0 && p.height>0 && p.drill>=0 && p.drill<min(p.width,p.height)) {"Некоректний розмір або отвір"}
            require(p.shape!="circle" || abs(p.width-p.height)<1e-6) {"Круглий пад має однакові розміри"}
        }
        require(overlaps(pads).isEmpty()) {"Пади перекриваються. Виправте геометрію перед експортом."}
    }
    fun overlaps(pads:List<CopperPad>):List<String> {
        fun axes(p:CopperPad):List<Pair<Double,Double>> {val t=Math.toRadians(p.rotation);return listOf(cos(t) to sin(t),-sin(t) to cos(t))}
        val result=mutableListOf<String>()
        pads.forEachIndexed {i,a->pads.drop(i+1).forEach {b->
            val aa=axes(a);val bb=axes(b)
            val hit=(aa+bb).all {axis->
                fun dot(v:Pair<Double,Double>)=abs(v.first*axis.first+v.second*axis.second)
                fun radius(p:CopperPad,ax:List<Pair<Double,Double>>)=p.width/2*dot(ax[0])+p.height/2*dot(ax[1])
                abs((a.x-b.x)*axis.first+(a.y-b.y)*axis.second)<radius(a,aa)+radius(b,bb)-1e-6
            }
            if(hit) result.add("${a.number} ↔ ${b.number}")
        }}
        return result
    }
    fun script(part:String,pads:List<CopperPad>):String {
        validate(pads)
        val name=fileName(part)+"_Ohmlette"
        return buildString {
            appendLine("// Ohmlette: copper pads only. mm, top view, X right, Y up.")
            appendLine("// Review pin mapping, mask/paste rules and clearances before manufacturing.")
            appendLine("Procedure CreateOhmletteFootprint;")
            appendLine("Var Lib : IPCB_Library; Comp : IPCB_LibComponent; Pad : IPCB_Pad;")
            appendLine("Begin")
            appendLine("  If PCBServer = Nil Then Exit;")
            appendLine("  Lib := PCBServer.GetCurrentPCBLibrary;")
            appendLine("  If Lib = Nil Then Begin ShowMessage('Open a PCB Library first.'); Exit; End;")
            appendLine("  Comp := Lib.GetComponentByName(${q(name)});")
            appendLine("  If Comp <> Nil Then Begin ShowMessage('Footprint already exists. Rename it first.'); Exit; End;")
            appendLine("  PCBServer.PreProcess;")
            appendLine("  Try")
            appendLine("    Comp := PCBServer.CreatePCBLibComp;")
            appendLine("    Comp.Name := ${q(name)};")
            appendLine("    Lib.RegisterComponent(Comp);")
            pads.forEach {p->
                appendLine("    Pad := PCBServer.PCBObjectFactory(ePadObject, eNoDimension, eCreate_Default);")
                appendLine("    Pad.Mode := ePadMode_Simple;")
                appendLine("    Pad.Name := ${q(p.number)};")
                appendLine("    Pad.X := MMsToCoord(${n(p.x)});")
                appendLine("    Pad.Y := MMsToCoord(${n(p.y)});")
                appendLine("    Pad.TopXSize := MMsToCoord(${n(p.width)});")
                appendLine("    Pad.TopYSize := MMsToCoord(${n(p.height)});")
                appendLine("    Pad.TopShape := ${if(p.shape=="rect") "eRectangular" else "eRounded"};")
                appendLine("    Pad.HoleSize := MMsToCoord(${n(p.drill)});")
                appendLine("    Pad.Layer := ${if(p.drill>0) "eMultiLayer" else "eTopLayer"};")
                appendLine("    Pad.Rotation := ${n(((p.rotation%360)+360)%360)};")
                appendLine("    Comp.AddPCBObject(Pad);")
                appendLine("    PCBServer.SendMessageToRobots(Comp.I_ObjectAddress, c_Broadcast, PCBM_BoardRegisteration, Pad.I_ObjectAddress);")
            }
            appendLine("    PCBServer.SendMessageToRobots(Lib.Board.I_ObjectAddress, c_Broadcast, PCBM_BoardRegisteration, Comp.I_ObjectAddress);")
            appendLine("  Finally PCBServer.PostProcess; End;")
            appendLine("  Lib.CurrentComponent := Comp;")
            appendLine("  Lib.Board.ViewManager_FullUpdate;")
            appendLine("  ShowMessage('Footprint created. Review it and save the PcbLib.');")
            appendLine("End;")
            appendLine("End.")
        }
    }
    fun write(output:OutputStream,part:String,pads:List<CopperPad>,geometryJson:String) {
        val pas=script(part,pads)
        ZipOutputStream(output).use {zip->
            fun entry(name:String,text:String) {zip.putNextEntry(ZipEntry(name));zip.write(text.toByteArray(Charsets.UTF_8));zip.closeEntry()}
            entry("Ohmlette.pas",pas)
            entry("Ohmlette.PrjScr","[Design]\r\nVersion=1.0\r\n[Document1]\r\nDocumentPath=Ohmlette.pas\r\n")
            entry("pads.json",geometryJson)
            entry("pads.tsv","number\tx_mm\ty_mm\twidth_mm\theight_mm\trotation_deg\tdrill_mm\n"+pads.joinToString("\n") {p->listOf(p.number,n(p.x),n(p.y),n(p.width),n(p.height),n(p.rotation),n(p.drill)).joinToString("\t")})
            entry("README.txt","""
                Ohmlette — футпрінт Altium, лише пади
                1. Розпакуйте ZIP на ПК.
                2. В Altium створіть або відкрийте PCB Library (.PcbLib).
                3. Відкрийте Ohmlette.PrjScr. Через File > Run Script виберіть CreateOhmletteFootprint (якщо команду приховано, знайдіть Run Script у пошуку команд).
                4. Зробіть PCB Library активним документом та запустіть процедуру.
                5. Перевірте створений футпрінт і збережіть бібліотеку як .PcbLib.
                ZIP містить генератор для Altium API, а не бінарний .PcbLib. Існуючий однойменний футпрінт не перезаписується.
                Використано поточні розміри, включно з вашими виправленнями. Координати мм, вигляд зверху, Y вгору. SMD — Top Layer; отвір > 0 — Multi-Layer з круглим отвором.
                Маска й паста визначаються правилами Altium. Шовкографія, courtyard, 3D-корпус та слоти не додаються. Перед виробництвом перевірте відповідність PDF і правила плати.
            """.trimIndent())
        }
    }
}
