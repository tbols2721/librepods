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
  System.out.println("11 public API selection/status policy assertions passed");
 }
}
