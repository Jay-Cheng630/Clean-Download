$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
[Console]::OutputEncoding = New-Object System.Text.UTF8Encoding($false)
try {
    Add-Type -TypeDefinition @'
using System;
using System.Runtime.InteropServices;

public static class CleanTrust {
    [StructLayout(LayoutKind.Sequential, CharSet=CharSet.Unicode)]
    struct FileInfo { public uint Size; [MarshalAs(UnmanagedType.LPWStr)] public string Path; public IntPtr Handle; public IntPtr Subject; }
    [StructLayout(LayoutKind.Sequential, CharSet=CharSet.Unicode)]
    struct TrustData {
        public uint Size; public IntPtr Policy; public IntPtr Sip; public uint UI; public uint Revocation;
        public uint Choice; public IntPtr File; public uint StateAction; public IntPtr State;
        public IntPtr Url; public uint Flags; public uint Context; public IntPtr SignatureSettings;
    }
    [DllImport("wintrust.dll", ExactSpelling=true)]
    static extern int WinVerifyTrust(IntPtr window, ref Guid action, ref TrustData data);
    public static uint Verify(string path) {
        var file = new FileInfo { Size=(uint)Marshal.SizeOf(typeof(FileInfo)), Path=path };
        IntPtr pointer = Marshal.AllocHGlobal(Marshal.SizeOf(typeof(FileInfo)));
        Marshal.StructureToPtr(file, pointer, false);
        var data = new TrustData { Size=(uint)Marshal.SizeOf(typeof(TrustData)), UI=2, Revocation=1,
            Choice=1, File=pointer, StateAction=1, Flags=0x80 };
        Guid action = new Guid("00AAC56B-CD44-11d0-8CC2-00C04FC295EE");
        try { return unchecked((uint)WinVerifyTrust(new IntPtr(-1), ref action, ref data)); }
        finally {
            data.StateAction=2; WinVerifyTrust(new IntPtr(-1), ref action, ref data);
            Marshal.DestroyStructure(pointer, typeof(FileInfo)); Marshal.FreeHGlobal(pointer);
        }
    }
    [ComImport, Guid("73DB1241-1E85-4581-8E4F-A81E1D0F8C57"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface Attachment {
        void SetClientTitle([MarshalAs(UnmanagedType.LPWStr)] string value);
        void SetClientGuid(ref Guid value);
        void SetLocalPath([MarshalAs(UnmanagedType.LPWStr)] string value);
        void SetFileName([MarshalAs(UnmanagedType.LPWStr)] string value);
        void SetSource([MarshalAs(UnmanagedType.LPWStr)] string value);
        void SetReferrer([MarshalAs(UnmanagedType.LPWStr)] string value);
        [PreserveSig] int CheckPolicy();
        void Prompt(IntPtr window, uint prompt, out uint action);
        void Save();
    }
    public static void Mark(string path, string source) {
        var attachment = (Attachment)Activator.CreateInstance(Type.GetTypeFromCLSID(new Guid("4125DD96-E03A-4103-8F70-E0597D803B9C")));
        try {
            Guid client = new Guid("DC3515EE-443B-47ED-B5BD-7BEB156410E7");
            attachment.SetClientGuid(ref client); attachment.SetLocalPath(path); attachment.SetSource(source);
            if (attachment.CheckPolicy() < 0) throw new InvalidOperationException("Attachment policy denied this file");
            attachment.Save();
        } finally { Marshal.FinalReleaseComObject(attachment); }
    }
}
'@
    $file = $env:CLEAN_DOWNLOAD_FILE
    if ($env:CLEAN_DOWNLOAD_ACTION -eq 'mark' -or $env:CLEAN_DOWNLOAD_ACTION -eq 'inspect') {
        [CleanTrust]::Mark($file, $env:CLEAN_DOWNLOAD_SOURCE)
        # Keep an explicit Internet zone even if Windows policy omitted it.
        $zone = "[ZoneTransfer]`r`nZoneId=3`r`nHostUrl=$($env:CLEAN_DOWNLOAD_SOURCE)`r`n"
        Set-Content -LiteralPath $file -Stream Zone.Identifier -Value $zone -Encoding ASCII
        if (-not (Get-Content -LiteralPath $file -Stream Zone.Identifier -Raw).Contains('ZoneId=3')) { throw 'Internet zone could not be retained' }
        if ($env:CLEAN_DOWNLOAD_ACTION -eq 'mark') {
            @{ status='MARKED'; publisher=''; detail='Windows Attachment Services and Internet zone retained' } | ConvertTo-Json -Compress
            return
        }
    }
    if ($env:CLEAN_DOWNLOAD_ACTION -eq 'verify' -or $env:CLEAN_DOWNLOAD_ACTION -eq 'inspect') {
        Import-Module "$PSHOME\Modules\Microsoft.PowerShell.Security\Microsoft.PowerShell.Security.psd1" -ErrorAction Stop
        $trust = [CleanTrust]::Verify($file)
        $signature = Get-AuthenticodeSignature -LiteralPath $file
        $publisher = ''
        if ($signature.SignerCertificate) { $publisher = $signature.SignerCertificate.GetNameInfo([Security.Cryptography.X509Certificates.X509NameType]::SimpleName, $false) }
        $state = 'UNKNOWN'
        if ($trust -eq 0 -and $signature.Status -eq 'Valid') { $state = 'VALID' }
        elseif ($trust -eq 2148204800 -and $signature.Status -eq 'NotSigned') { $state = 'UNSIGNED' }
        elseif ($trust -eq 2148081682 -or $trust -eq 2148204814 -or $trust -eq 2148081683) { $state = 'UNKNOWN' }
        elseif ($trust -eq 2148204812 -or $signature.Status -eq 'HashMismatch' -or $signature.Status -eq 'NotTrusted') { $state = 'INVALID' }
        @{ status=$state; publisher=$publisher; detail=('WinVerifyTrust=0x{0:X8}; Authenticode={1}; {2}' -f $trust,$signature.Status,$signature.StatusMessage) } | ConvertTo-Json -Compress
    } else { throw 'Unsupported action' }
} catch {
    @{ status='UNKNOWN'; publisher=''; detail=$_.Exception.ToString() } | ConvertTo-Json -Compress
}
