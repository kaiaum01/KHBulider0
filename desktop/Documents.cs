using System.IO;
using System.IO.Compression;
using System.Security;

public partial class Studio {
    static void WritePart(ZipArchive archive, string name, string xml) {
        using (var writer = new StreamWriter(archive.CreateEntry(name).Open())) writer.Write(xml);
    }
    static void WriteDocx(string path, string text) {
        using (var file = File.Create(path))
        using (var zip = new ZipArchive(file,ZipArchiveMode.Create)) {
            WritePart(zip,"[Content_Types].xml","<Types xmlns='http://schemas.openxmlformats.org/package/2006/content-types'><Default Extension='rels' ContentType='application/vnd.openxmlformats-package.relationships+xml'/><Override PartName='/word/document.xml' ContentType='application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml'/></Types>");
            WritePart(zip,"_rels/.rels","<Relationships xmlns='http://schemas.openxmlformats.org/package/2006/relationships'><Relationship Id='rId1' Type='http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument' Target='word/document.xml'/></Relationships>");
            var body = new System.Text.StringBuilder("<w:document xmlns:w='http://schemas.openxmlformats.org/wordprocessingml/2006/main'><w:body>");
            int index = 0;
            foreach(string line in text.Replace("\r","").Split('\n')) {
                bool heading = index==0 || index==4;
                body.Append("<w:p><w:r><w:rPr><w:rFonts w:ascii='Calibri' w:hAnsi='Calibri'/>");
                if(heading) body.Append("<w:b/><w:color w:val='25533C'/><w:sz w:val='30'/>");
                body.Append("</w:rPr><w:t xml:space='preserve'>").Append(SecurityElement.Escape(line)).Append("</w:t></w:r></w:p>");
                index++;
            }
            WritePart(zip,"word/document.xml",body.Append("</w:body></w:document>").ToString());
        }
    }
}
