/* SPDX-License-Identifier: GPL-3.0-or-later */
package io.github.tbols2721.budslocal;
public final class DevicePolicyTest {
 public static void main(String[] args){
  assert DevicePolicy.sameAddress("AA:BB:CC:DD:EE:FF","aa:bb:cc:dd:ee:ff");
  assert !DevicePolicy.sameAddress("AA:BB:CC:DD:EE:FF","AA:BB:CC:DD:EE:FE");
  assert !DevicePolicy.sameAddress(null,"AA:BB:CC:DD:EE:FF");
  assert !DevicePolicy.sameAddress("anything","anything");
  assert DevicePolicy.suffix("AA:BB:CC:DD:EE:FF").equals("EE:FF");
  assert DevicePolicy.batteryValue(new byte[]{100})==100;
  assert DevicePolicy.batteryValue(new byte[]{0})==0;
  assert DevicePolicy.batteryValue(null)==null;
  assert DevicePolicy.batteryValue(new byte[]{(byte)255})==null;
  assert DevicePolicy.batteryValue(new byte[]{1,2})==null;
  assert DevicePolicy.profileState(-1).equals("Unavailable");
  String a="AA:BB:CC:DD:EE:FF",b="AA:BB:CC:DD:EE:FE";
  assert DevicePolicy.currentEpoch(true,4,4);
  assert !DevicePolicy.currentEpoch(false,4,4);
  assert !DevicePolicy.currentEpoch(true,5,4);
  assert DevicePolicy.validTarget(true,true,true,true,a,a);
  assert !DevicePolicy.validTarget(false,true,true,true,a,a);
  assert !DevicePolicy.validTarget(true,false,true,true,a,a);
  assert !DevicePolicy.validTarget(true,true,false,true,a,a);
  assert !DevicePolicy.validTarget(true,true,true,false,a,a);
  assert !DevicePolicy.validTarget(true,true,true,true,a,b);
  var s=java.util.UUID.fromString("0000180f-0000-1000-8000-00805f9b34fb");
  var c=java.util.UUID.fromString("00002a19-0000-1000-8000-00805f9b34fb");
  assert DevicePolicy.batteryMatch(s,c,s,c,1,1,2,2);
  assert !DevicePolicy.batteryMatch(s,c,c,c,1,1,2,2);
  assert !DevicePolicy.batteryMatch(s,c,s,s,1,1,2,2);
  assert !DevicePolicy.batteryMatch(s,c,s,c,1,2,2,2);
  assert !DevicePolicy.batteryMatch(s,c,s,c,1,1,2,3);
  System.out.println("25 public API selection/status/lifecycle policy assertions passed");
 }
}
