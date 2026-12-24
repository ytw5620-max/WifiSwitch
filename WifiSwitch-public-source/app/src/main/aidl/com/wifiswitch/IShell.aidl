package com.wifiswitch;
interface IShell {
    void destroy() = 16777114;
    String connect(String ssid, String security, String password) = 0;
    String status(String ssid) = 1;
}
