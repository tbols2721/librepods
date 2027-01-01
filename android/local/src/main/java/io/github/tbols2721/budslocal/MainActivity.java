/* SPDX-License-Identifier: GPL-3.0-or-later
 * Local companion edition of the LibrePods fork; upstream attribution in README.
 * All device operations here use public Android APIs and the user's selected pair.
 */
package io.github.tbols2721.budslocal;

import android.Manifest;
import android.app.*;
import android.bluetooth.*;
import android.companion.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;

public final class MainActivity extends Activity {
    private static final int PERMISSION=20, ASSOCIATE=21;
    private static final int BG=0xff10181b, CARD=0xff203036, FG=0xffedf6f5, MUTED=0xffadbdc2, ACCENT=0xff80cbc4;
    private static final UUID BATTERY_SERVICE=UUID.fromString("0000180f-0000-1000-8000-00805f9b34fb"), BATTERY_LEVEL=UUID.fromString("00002a19-0000-1000-8000-00805f9b34fb");
    private final Handler main=new Handler(Looper.getMainLooper());
    private BluetoothAdapter adapter;
    private BluetoothProfile a2dp,headset;
    private BluetoothGatt batteryGatt;
    private boolean active,requestingAssociation,requestedA2dp,requestedHeadset;
    private String selectedAddress, batteryText="Not requested", message="Choose an already paired device to begin.";
    private TextView selectedView, statusView, batteryView, messageView, counterView;
    private Button permissionButton,chooseButton,connectButton,batteryButton,forgetButton;
    private SeekBar volume;
    private boolean settingVolume;
    private final Runnable refreshTask=new Runnable(){public void run(){if(active){openProfiles();refresh();main.postDelayed(this,2500);}}};
    private final Runnable batteryTimeout=()->finishBattery("Battery read timed out; standard Battery Service may be unsupported.");
    private final BluetoothProfile.ServiceListener profiles=new BluetoothProfile.ServiceListener(){
        public void onServiceConnected(int profile,BluetoothProfile proxy){main.post(()->{if(!active){closeProxy(profile,proxy);return;}if(profile==BluetoothProfile.A2DP)a2dp=proxy;else if(profile==BluetoothProfile.HEADSET)headset=proxy;refresh();});}
        public void onServiceDisconnected(int profile){main.post(()->{if(profile==BluetoothProfile.A2DP){a2dp=null;requestedA2dp=false;}else if(profile==BluetoothProfile.HEADSET){headset=null;requestedHeadset=false;}refresh();});}
    };
    @Override public void onCreate(Bundle state){super.onCreate(state);BluetoothManager bm=getSystemService(BluetoothManager.class);adapter=bm==null?null:bm.getAdapter();selectedAddress=getPreferences(MODE_PRIVATE).getString("selected_bond",null);buildUi();}
    private int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private LinearLayout column(){LinearLayout x=new LinearLayout(this);x.setOrientation(LinearLayout.VERTICAL);return x;}
    private TextView text(String value,int sp,int color,boolean bold){TextView x=new TextView(this);x.setText(value);x.setTextSize(sp);x.setTextColor(color);if(bold)x.setTypeface(Typeface.DEFAULT,Typeface.BOLD);x.setPadding(0,dp(4),0,dp(5));return x;}
    private void add(LinearLayout dest,View view){dest.addView(view,new LinearLayout.LayoutParams(-1,-2));}
    private Button button(LinearLayout dest,String label,Runnable action){Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setMinHeight(dp(48));b.setMinimumHeight(dp(48));b.setTextColor(FG);b.setOnClickListener(v->action.run());add(dest,b);return b;}
    private LinearLayout card(LinearLayout root,String title){LinearLayout c=column();c.setPadding(dp(16),dp(12),dp(16),dp(14));GradientDrawable drawable=new GradientDrawable();drawable.setColor(CARD);drawable.setCornerRadius(dp(16));c.setBackground(drawable);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(8),0,dp(8));root.addView(c,lp);add(c,text(title,19,ACCENT,true));return c;}
    private void buildUi(){
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(BG);
        LinearLayout root=column();root.setPadding(dp(18),dp(20),dp(18),dp(20));scroll.addView(root);setContentView(scroll);
        root.setOnApplyWindowInsetsListener((v,insets)->{android.graphics.Insets b=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(dp(18)+b.left,dp(20)+b.top,dp(18)+b.right,dp(20)+b.bottom);return insets;});
        add(root,text("Buds Local",31,FG,true));add(root,text("Paired earbuds • Pixel-friendly • local only",15,MUTED,false));
        LinearLayout device=card(root,"Your paired device");selectedView=text("No device selected",20,FG,true);add(device,selectedView);
        statusView=text("Bluetooth status unavailable",16,FG,false);add(device,statusView);
        permissionButton=button(device,"Allow nearby devices",()->requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},PERMISSION));
        chooseButton=button(device,"Choose paired device",this::chooseDevice);
        connectButton=button(device,"Connect selected device",this::connectSelected);
        button(device,"Open Bluetooth settings",()->openSettings(Settings.ACTION_BLUETOOTH_SETTINGS));
        forgetButton=button(device,"Forget local selection",this::forget);
        messageView=text(message,14,MUTED,false);add(device,messageView);
        LinearLayout bat=card(root,"Battery • standard GATT only");batteryView=text(batteryText,17,FG,false);add(bat,batteryView);
        batteryButton=button(bat,"Read selected device battery",this::readBattery);
        add(bat,text("One reading only, for the chosen bonded device. AirPods may not expose a standard battery service; case and separate earbud levels are not inferred.",14,MUTED,false));
        LinearLayout audio=card(root,"Phone media volume");counterView=text("",16,FG,false);add(audio,counterView);
        volume=new SeekBar(this);volume.setContentDescription("Phone media volume on current audio route");volume.setMinimumHeight(dp(48));add(audio,volume);
        volume.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar b){} public void onStopTrackingTouch(SeekBar b){} public void onProgressChanged(SeekBar b,int progress,boolean user){if(user&&!settingVolume){AudioManager am=getSystemService(AudioManager.class);if(am!=null){try{am.setStreamVolume(AudioManager.STREAM_MUSIC,progress,0);}catch(RuntimeException ignored){message="System did not allow volume change.";}refreshVolume();}}}});
        add(audio,text("This adjusts the phone's current media route, not an independent earbud volume.",14,MUTED,false));button(audio,"Open sound settings",()->openSettings(Settings.ACTION_SOUND_SETTINGS));
        LinearLayout capabilities=card(root,"AirPods Pro 3 capability limits");add(capabilities,text("Available: paired Bluetooth audio profile status, system connection controls, phone media volume and standard Battery Service when the selected device supports it.",15,FG,false));
        add(capabilities,text("Not available through a supported public Android API: proprietary AirPods ANC/transparency modes, ear-detection controls, hearing settings, case-specific battery, head gestures, Find My or Apple vendor identity. No permission bypass is used.",15,MUTED,false));
        LinearLayout privacy=card(root,"Privacy and diagnostics");add(privacy,text("No Internet permission, background scanning, root, Xposed, analytics or cloud backup. Only your selected paired address is saved locally; other devices are never stored. Battery reads stop when this screen leaves the foreground.",15,FG,false));
        button(privacy,"Copy redacted diagnostics",this::copyDiagnostics);button(privacy,"License and source notices",this::license);add(privacy,text("Independent local companion based on the LibrePods GPL-3.0-or-later fork. No endorsement by Apple or the upstream project. Device names are user-editable labels.",14,MUTED,false));
    }
    private boolean permitted(){return checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)==PackageManager.PERMISSION_GRANTED;}
    private boolean enabled(){if(adapter==null||!permitted())return false;try{return adapter.isEnabled();}catch(SecurityException e){return false;}}
    private BluetoothDevice selected(){if(!enabled()||selectedAddress==null)return null;try{for(BluetoothDevice d:adapter.getBondedDevices())if(DevicePolicy.sameAddress(selectedAddress,d.getAddress()))return d;}catch(SecurityException ignored){}return null;}
    private String label(BluetoothDevice d){try {String n=d.getName();return n==null||n.isBlank()?"Unnamed paired device":n.length()>100?n.substring(0,100):n;}catch(SecurityException e){return "Paired device";}}
    private String state(BluetoothProfile p,BluetoothDevice d){if(p==null||d==null)return "Unavailable";try{return DevicePolicy.profileState(p.getConnectionState(d));}catch(RuntimeException e){return "Unavailable";}}
    private void refresh(){if(selectedView==null)return;boolean granted=permitted(),ready=enabled();BluetoothDevice d=selected();permissionButton.setVisibility(granted?View.GONE:View.VISIBLE);chooseButton.setEnabled(ready);connectButton.setEnabled(d!=null&&!requestingAssociation);batteryButton.setEnabled(d!=null&&batteryGatt==null);forgetButton.setEnabled(selectedAddress!=null&&!requestingAssociation);selectedView.setText(d==null?"No available device selected":label(d));statusView.setText(!granted?"Nearby devices permission is required.":adapter==null?"Bluetooth unavailable on this device.":!ready?"Bluetooth is off.":d==null?"Select a bonded Bluetooth device.":"Paired • A2DP: "+state(a2dp,d)+"\nHeadset: "+state(headset,d));batteryView.setText(batteryText);messageView.setText(message);refreshVolume();}
    private void refreshVolume(){AudioManager am=getSystemService(AudioManager.class);if(am==null||volume==null)return;try{settingVolume=true;int max=am.getStreamMaxVolume(AudioManager.STREAM_MUSIC),now=am.getStreamVolume(AudioManager.STREAM_MUSIC);volume.setMax(max);volume.setProgress(now);counterView.setText(now+" / "+max);}catch(RuntimeException ignored){}finally{settingVolume=false;}}
    private void chooseDevice(){if(!enabled())return;try{List<BluetoothDevice> paired=new ArrayList<>(adapter.getBondedDevices());paired.sort(Comparator.comparing(this::label,String.CASE_INSENSITIVE_ORDER));if(paired.isEmpty()){message="No paired devices. Pair your earbuds in Bluetooth settings first.";refresh();return;}String[] names=new String[paired.size()];for(int i=0;i<paired.size();i++)names[i]=label(paired.get(i))+" · "+DevicePolicy.suffix(paired.get(i).getAddress());new AlertDialog.Builder(this).setTitle("Choose your paired earbuds").setItems(names,(dialog,which)->{if(!DevicePolicy.sameAddress(selectedAddress,paired.get(which).getAddress()))forgetAssociation(selectedAddress);finishBattery("Not requested");selectedAddress=paired.get(which).getAddress();getPreferences(MODE_PRIVATE).edit().putString("selected_bond",selectedAddress).apply();message="Selected locally. This does not change the system connection.";refresh();}).setNegativeButton("Cancel",null).show();}catch(RuntimeException e){message="Could not read paired devices with current permissions.";refresh();}}
    private void forget(){forgetAssociation(selectedAddress);finishBattery("Not requested");selectedAddress=null;getPreferences(MODE_PRIVATE).edit().remove("selected_bond").apply();message="Local selection cleared. Android pairing is unchanged.";refresh();}
    private CompanionDeviceManager cdm(){return getSystemService(CompanionDeviceManager.class);}
    private AssociationInfo association(String address){if(address==null)return null;CompanionDeviceManager m=cdm();if(m==null)return null;try{for(AssociationInfo a:m.getMyAssociations())if(a.getDeviceMacAddress()!=null&&DevicePolicy.sameAddress(address,a.getDeviceMacAddress().toString()))return a;}catch(RuntimeException ignored){}return null;}
    private void forgetAssociation(String address){AssociationInfo a=association(address);if(a!=null)try{cdm().disassociate(a.getId());}catch(RuntimeException ignored){}}
    private void connectSelected(){BluetoothDevice d=selected();if(d==null)return;if(Build.VERSION.SDK_INT<37||cdm()==null){message="Use Android Bluetooth settings to connect on this OS.";refresh();openSettings(Settings.ACTION_BLUETOOTH_SETTINGS);return;}String exact=selectedAddress;if(association(exact)!=null){connectPublic(d);return;}requestingAssociation=true;message="Confirm the exact selected paired device in Android's companion dialog.";refresh();try{AssociationRequest request=new AssociationRequest.Builder().setSingleDevice(true).addDeviceFilter(new BluetoothDeviceFilter.Builder().setAddress(exact).build()).build();cdm().associate(request,getMainExecutor(),new CompanionDeviceManager.Callback(){@Override public void onAssociationPending(IntentSender sender){if(!DevicePolicy.sameAddress(exact,selectedAddress)){requestingAssociation=false;refresh();return;}try{startIntentSenderForResult(sender,ASSOCIATE,null,0,0,0);}catch(IntentSender.SendIntentException e){requestingAssociation=false;message="Could not open Android confirmation. Use Bluetooth settings.";refresh();}}@Override public void onAssociationCreated(AssociationInfo info){requestingAssociation=false;boolean matches=info.getDeviceMacAddress()!=null&&DevicePolicy.sameAddress(exact,info.getDeviceMacAddress().toString())&&DevicePolicy.sameAddress(exact,selectedAddress);if(matches){BluetoothDevice chosen=selected();if(active&&chosen!=null)connectPublic(chosen);else{message="Association confirmed. Tap Connect when you return.";refresh();}}else{try{cdm().disassociate(info.getId());}catch(RuntimeException ignored){}message="Association not used; choose and confirm the device again.";refresh();}}@Override public void onFailure(CharSequence ignored){requestingAssociation=false;message="Association not completed. Use Bluetooth settings to connect.";refresh();}});}catch(RuntimeException e){requestingAssociation=false;message="Companion confirmation unavailable. Use Bluetooth settings.";refresh();}}
    private void connectPublic(BluetoothDevice device){if(Build.VERSION.SDK_INT<37||!permitted()||!DevicePolicy.sameAddress(device.getAddress(),selectedAddress)||association(selectedAddress)==null)return;try{int result=device.connect();message=result==BluetoothStatusCodes.SUCCESS?"Connection requested; wait for Android profile status.":"Android did not accept the connection request. Use Bluetooth settings.";}catch(RuntimeException e){message="Public connection unavailable. Use Bluetooth settings.";}refresh();}
    @Override protected void onActivityResult(int req,int res,Intent data){super.onActivityResult(req,res,data);if(req==ASSOCIATE&&res!=RESULT_OK){requestingAssociation=false;message="Association cancelled. No connection initiated.";refresh();}}
    private void readBattery(){BluetoothDevice d=selected();if(d==null||batteryGatt!=null)return;String exact=selectedAddress;batteryText="Reading standard battery service…";try{batteryGatt=d.connectGatt(this,false,new BluetoothGattCallback(){
        @Override public void onConnectionStateChange(BluetoothGatt g,int status,int newState){main.post(()->{if(!validGatt(g,exact))return;if(status!=BluetoothGatt.GATT_SUCCESS||newState==BluetoothProfile.STATE_DISCONNECTED){finishBattery("Standard battery data unavailable.");return;}if(newState==BluetoothProfile.STATE_CONNECTED)try{if(!g.discoverServices())finishBattery("Battery service discovery unavailable.");}catch(RuntimeException e){finishBattery("Battery service discovery unavailable.");}});}
        @Override public void onServicesDiscovered(BluetoothGatt g,int status){main.post(()->{if(!validGatt(g,exact))return;BluetoothGattService service=status==BluetoothGatt.GATT_SUCCESS?g.getService(BATTERY_SERVICE):null;BluetoothGattCharacteristic c=service==null?null:service.getCharacteristic(BATTERY_LEVEL);try{if(c==null||(c.getProperties()&BluetoothGattCharacteristic.PROPERTY_READ)==0||!g.readCharacteristic(c))finishBattery("Selected device does not expose a readable standard Battery Service.");}catch(RuntimeException e){finishBattery("Standard battery data unavailable.");}});}
        @Override public void onCharacteristicRead(BluetoothGatt g,BluetoothGattCharacteristic c,byte[] value,int status){main.post(()->{if(!validGatt(g,exact))return;Integer level=status==BluetoothGatt.GATT_SUCCESS&&BATTERY_LEVEL.equals(c.getUuid())?DevicePolicy.batteryValue(value):null;finishBattery(level==null?"Standard battery data unavailable.":level+"% • selected device's standard service (not separate buds or case)");});}
    },BluetoothDevice.TRANSPORT_LE);if(batteryGatt==null){finishBattery("Standard battery connection unavailable.");return;}main.postDelayed(batteryTimeout,12000);refresh();}catch(RuntimeException e){finishBattery("Standard battery connection unavailable.");}}
    private boolean validGatt(BluetoothGatt g,String exact){return active&&g==batteryGatt&&permitted()&&DevicePolicy.sameAddress(exact,selectedAddress);}
    private void finishBattery(String note){main.removeCallbacks(batteryTimeout);BluetoothGatt g=batteryGatt;batteryGatt=null;if(g!=null){try{g.disconnect();}catch(RuntimeException ignored){}try{g.close();}catch(RuntimeException ignored){}}batteryText=note;refresh();}
    private void license(){try{String license,notice;try(java.io.InputStream f=getAssets().open("COPYING")){license=new String(f.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);}try(java.io.InputStream f=getAssets().open("NOTICE.txt")){notice=new String(f.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);}new AlertDialog.Builder(this).setTitle("GPL license and source notices").setMessage(notice+"\n\n"+license).setPositiveButton("Close",null).show();}catch(java.io.IOException e){message="Local license text unavailable.";refresh();}}
    private void openSettings(String action){try{startActivity(new Intent(action));}catch(ActivityNotFoundException e){message="Android settings screen unavailable.";refresh();}}
    private void copyDiagnostics(){BluetoothDevice d=selected();String safe="Buds Local\nAndroid API: "+Build.VERSION.SDK_INT+"\nPermission granted: "+permitted()+"\nBluetooth enabled: "+enabled()+"\nSelected bonded device: "+(d!=null)+"\nA2DP: "+state(a2dp,d)+"\nHeadset: "+state(headset,d)+"\nNo device name, address, or pairing keys included.";ClipboardManager cm=getSystemService(ClipboardManager.class);if(cm!=null){cm.setPrimaryClip(ClipData.newPlainText("Buds Local diagnostics",safe));message="Redacted diagnostics copied on request.";refresh();}}
    private void openProfiles(){if(!active||!enabled())return;try{if(!requestedA2dp){requestedA2dp=adapter.getProfileProxy(this,profiles,BluetoothProfile.A2DP);}if(!requestedHeadset){requestedHeadset=adapter.getProfileProxy(this,profiles,BluetoothProfile.HEADSET);}}catch(RuntimeException ignored){}}
    private void closeProxy(int type,BluetoothProfile p){if(adapter!=null&&p!=null)try{adapter.closeProfileProxy(type,p);}catch(RuntimeException ignored){}}
    @Override protected void onStart(){super.onStart();active=true;openProfiles();main.removeCallbacks(refreshTask);main.post(refreshTask);}
    @Override protected void onResume(){super.onResume();refresh();}
    @Override protected void onStop(){active=false;main.removeCallbacks(refreshTask);if(batteryGatt!=null)finishBattery("Battery read stopped while leaving this screen.");closeProxy(BluetoothProfile.A2DP,a2dp);closeProxy(BluetoothProfile.HEADSET,headset);a2dp=null;headset=null;requestedA2dp=false;requestedHeadset=false;super.onStop();}
    @Override public void onRequestPermissionsResult(int req,String[] names,int[] grants){super.onRequestPermissionsResult(req,names,grants);if(req==PERMISSION){message=permitted()?"Permission granted. Choose a paired device.":"Permission denied. No Bluetooth devices were read.";openProfiles();refresh();}}
}
