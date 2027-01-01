/* SPDX-License-Identifier: GPL-3.0-or-later */
package io.github.tbols2721.budslocal;

import java.util.Locale;

/** Pure rules used by the UI. Names are labels, not hardware identity. */
final class DevicePolicy {
    private DevicePolicy() {}
    static boolean sameAddress(String a,String b) {
        return a!=null && b!=null && a.matches("(?i)[0-9a-f]{2}(:[0-9a-f]{2}){5}") && a.equalsIgnoreCase(b);
    }
    static String profileState(int state) {
        return switch(state){case 0->"Disconnected";case 1->"Connecting";case 2->"Connected";case 3->"Disconnecting";default->"Unavailable";};
    }
    static Integer batteryValue(byte[] value) {
        if(value==null||value.length!=1)return null;
        int level=value[0]&255;return level<=100?level:null;
    }
    static String suffix(String address) {
        if(!sameAddress(address,address))return "unknown";
        return address.substring(address.length()-5).toUpperCase(Locale.ROOT);
    }
    static boolean currentEpoch(boolean resumed,long current,long received){return resumed&&current==received;}
    static boolean validTarget(boolean resumed,boolean permission,boolean enabled,boolean bonded,String selected,String requested){return resumed&&permission&&enabled&&bonded&&sameAddress(selected,requested);}
    static boolean batteryMatch(java.util.UUID expectedService,java.util.UUID expectedLevel,java.util.UUID actualService,java.util.UUID actualLevel,int expectedServiceId,int actualServiceId,int expectedCharId,int actualCharId){return expectedService.equals(actualService)&&expectedLevel.equals(actualLevel)&&expectedServiceId==actualServiceId&&expectedCharId==actualCharId;}
}
