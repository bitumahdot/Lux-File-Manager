package com.luxfilemanager.app.shizuku;

interface ILuxShellService {
    void destroy() = 16777114;
    void exit() = 1;
    int getUid() = 2;
    String getSelinuxContext() = 3;
    String listDirectoryJson(String path, boolean showHidden) = 4;
    long getDirectorySize(String path) = 5;
    String getDevicePropsJson() = 6;
    String getPackagePathInfoJson(String packageName) = 7;
}
