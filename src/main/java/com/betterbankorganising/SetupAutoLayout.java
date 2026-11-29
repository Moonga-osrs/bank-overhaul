/*
 * BSD 2-Clause License
 *
 * Copyright (c) 2021, geheur
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *    list of conditions and the following disclaimer.
 *
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDER OR CONTRIBUTORS BE LIABLE
 * FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL
 * DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR
 * SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER
 * CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY,
 * OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE
 * OF THIS SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.betterbankorganising;

import com.betterbankorganising.tabs.Layout;
import java.util.*;

/** Adapted from geheur's Bank Tag Layouts generator (d26417d9); see THIRD_PARTY_NOTICES. */
final class SetupAutoLayout
{
    private SetupAutoLayout() { }

    static Layout generate(Layout previous, Map<Integer,Integer> gear, List<Integer> inventory,
        List<Integer> pouch, AutoLayoutStyle style)
    {
        return style == AutoLayoutStyle.PRESETS ? presets(previous,gear,inventory,pouch) : zigzag(previous,gear,inventory,pouch);
    }

    private static Layout zigzag(Layout previous, Map<Integer,Integer> gear, List<Integer> inventory, List<Integer> pouch)
    {
        Layout result = new Layout(previous.getTag());
        int next = placeZigzag(result,new ArrayList<>(gear.values()),0);
        List<Integer> compact = new ArrayList<>();
        for (int item : inventory) if (item > 0) compact.add(item);
        // Match the source plugin's default duplicate limit of four consecutive items.
        List<Integer> limited = new ArrayList<>();
        for (int start=0; start<compact.size();)
        {
            int end=start+1; while(end<compact.size() && compact.get(end).equals(compact.get(start))) end++;
            limited.addAll(Collections.nCopies(end-start > 4 ? 1 : end-start,compact.get(start))); start=end;
        }
        next = placeZigzag(result,limited,next);
        for (int item : pouch) if(item > 0) result.setItemAtPos(item,next++);
        if (!pouch.isEmpty()) next = ((next+7)/8)*8;
        // Keep safe existing slots and move displaced items below the setup.
        for(int slot=0;slot<previous.size();slot++)
            if(previous.getItemAtPos(slot)>0 && result.getItemAtPos(slot)<=0) result.setItemAtPos(previous.getItemAtPos(slot),slot);
        for(int item : previous.getLayout()) if(item>0 && result.count(item)==0) result.addItemAfter(item,next++);
        return result;
    }

    private static int placeZigzag(Layout result,List<Integer> items,int start)
    {
        int index=start;
        for(int item:items) if(item>0)
        {
            int slot=(index/16)*16+(index%2)*8+(index%16)/2;
            result.setItemAtPos(item,slot); index++;
        }
        return items.isEmpty() ? start : ((result.size()-1)/16+1)*16;
    }

    private static Layout presets(Layout previous, Map<Integer,Integer> gear,List<Integer> inventory,List<Integer> pouch)
    {
        Layout result=new Layout(previous.getTag());
        int[] positions={1,8,9,16,17,18,-1,25,-1,32,33,-1,34,10};
        gear.forEach((slot,item)-> { if(slot>=0 && slot<positions.length && positions[slot]>=0) result.setItemAtPos(item,positions[slot]); });
        for(int slot=0;slot<Math.min(28,inventory.size());slot++) if(inventory.get(slot)>0)
            result.setItemAtPos(inventory.get(slot),(slot/4)*8+4+slot%4);
        for(int slot=0;slot<pouch.size();slot++) if(pouch.get(slot)>0) result.setItemAtPos(pouch.get(slot),40+slot);
        for(int slot=0;slot<previous.size();slot++) if(previous.getItemAtPos(slot)>0 && allowed(slot))
            result.setItemAtPos(previous.getItemAtPos(slot),slot);
        for(int slot=0;slot<previous.size();slot++)
        {
            int item=previous.getItemAtPos(slot); if(item<=0 || allowed(slot) || result.count(item)>0) continue;
            int free=0; while(!allowed(free) || result.getItemAtPos(free)>0) free++;
            result.setItemAtPos(item,free);
        }
        return result;
    }

    private static boolean allowed(int slot)
    { return slot>=56 || slot>=48 && slot<52; }
}
