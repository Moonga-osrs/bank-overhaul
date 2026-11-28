package com.betterbankorganising;

import java.util.ArrayList;
import java.util.List;

public final class BankLibrary
{
    public int version = 1;
    public List<String> folders = new ArrayList<>();
    public List<BankTab> tabs = new ArrayList<>();
    public java.util.Map<String, BankFolder> folderSettings = new java.util.LinkedHashMap<>();
    public List<String> rootOrder = new ArrayList<>();
}
