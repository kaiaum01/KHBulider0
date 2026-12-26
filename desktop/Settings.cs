using System;
using System.IO;
using System.Web.Script.Serialization;

public class DesktopSettings {
    public string fullName = "Kaio Henrique";
    public string companyName = "KH Engenharia";
    public string creaNumber = "CREA-PR PR-232385/D";
    public string cityState = "Umuarama - PR";
    public string phone = "";
    public string email = "";
    public string documentId = "";
    public double defaultBdiPercent = 15.0;
    public int defaultProposalValidityDays = 15;
    public string defaultDimensionUnit = "M";
    public string defaultLightingPreset = "STUDIO";
    public string defaultIfcSchema = "IFC4";
    public bool defaultSnapToGrid = true;
    public bool defaultInferenceSnap = true;
    public bool autoCheckUpdates = true;
    public bool showOfflineBanner = true;

    public static string DefaultPath() {
        string dir = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData), "KHEngenharia");
        return Path.Combine(dir, "settings.json");
    }

    public static DesktopSettings Load() {
        return LoadFrom(DefaultPath());
    }

    public static DesktopSettings LoadFrom(string path) {
        try {
            if (!File.Exists(path)) return new DesktopSettings();
            string json = File.ReadAllText(path);
            var s = new JavaScriptSerializer().Deserialize<DesktopSettings>(json);
            if (s == null) return new DesktopSettings();
            if (s.defaultBdiPercent < 0.0 || s.defaultBdiPercent > 200.0) s.defaultBdiPercent = 15.0;
            if (s.defaultProposalValidityDays < 1 || s.defaultProposalValidityDays > 365) s.defaultProposalValidityDays = 15;
            if (string.IsNullOrWhiteSpace(s.defaultDimensionUnit)) s.defaultDimensionUnit = "M";
            if (string.IsNullOrWhiteSpace(s.defaultLightingPreset)) s.defaultLightingPreset = "STUDIO";
            if (string.IsNullOrWhiteSpace(s.defaultIfcSchema)) s.defaultIfcSchema = "IFC4";
            return s;
        } catch {
            return new DesktopSettings();
        }
    }

    public void Save() { SaveTo(DefaultPath()); }

    public void SaveTo(string path) {
        string dir = Path.GetDirectoryName(path);
        if (!string.IsNullOrEmpty(dir) && !Directory.Exists(dir)) Directory.CreateDirectory(dir);
        File.WriteAllText(path, new JavaScriptSerializer().Serialize(this));
    }

    public string AuthorDisplay() {
        string n = string.IsNullOrWhiteSpace(fullName) ? "Responsável técnico" : fullName.Trim();
        return n;
    }

    public string OrganizationDisplay() {
        string c = string.IsNullOrWhiteSpace(companyName) ? "KH Engenharia" : companyName.Trim();
        if (!string.IsNullOrWhiteSpace(creaNumber)) return c + " - " + creaNumber.Trim();
        return c;
    }
}
