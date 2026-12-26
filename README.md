# virtual-joystick-android

Use an Android phone as a game controller for a Windows PC or, over Bluetooth, for another device,
or add an on-screen joystick to your own Android app.

This is a fork of [controlwear/virtual-joystick-android](https://github.com/controlwear/virtual-joystick-android),
a joystick view library for Android. The fork updates its build, fixes touch bugs and adds a
controller app, **Virtual Joystick**.

- [The controller app](#the-controller-app): [features](#features), [requirements](#requirements), [setup](#setup)
- [The joystick library](#the-joystick-library)
- [Building from source](#building-from-source)
- [Credits](#credits) and [license](#license)

## The controller app

The app sends its controls to
[virtual-joystick-receiver](https://github.com/zhoeryamh/virtual-joystick-receiver), which runs on
the PC and shows each phone to games as an Xbox 360 controller. Over Bluetooth the phone is a
gamepad by itself, for another phone, a tablet or anything else which takes one, with nothing to
install there.

### Features

**Controls**
- Two analog sticks, with L3 and R3
- D-pad with diagonals, which the thumb can slide around
- A, B, X, Y, LB, RB, LT, RT, Back and Start
- Many fingers at once. Each control follows only the finger that took hold of it, so a stray
  touch does not move a stick

**Layout**, under **Settings**
- Three built-in layouts: **Default**, **Racing** (large LT and RT under the right thumb instead of
  the right stick) and **Shooter** (larger triggers, and a floating right stick to aim with anywhere
  on the right side)
- Each stick can be **Floating**: it appears where the thumb lands inside an area you drag and set
  the width and height of, with a faint L or R marking it. With **Follows** the circle comes along
  with a thumb which goes past its edge, otherwise the knob stops there. Buttons lying on the area
  still work
- **Edit layout** to drag any control where you like, change its size from 50% to 200%, or hide it.
  The gear button cannot be hidden. Nothing is sent to the PC while editing
- Controls can be grouped, to be moved, resized and hidden together. A, B, X and Y start as one
  group, with a switch to separate them
- Your own layouts are saved by name, and can be renamed and deleted. Changing a built-in one saves
  it as a new layout
- The editor's window can be dragged by its title off what lies under it
- A layout is positions, sizes and groups only, the other settings are the same for all of them
- The **Look** page of the editor changes the selected control: its color, the color of its text,
  icon or knob, how see-through it is (up to 80%) and the text on a button (up to 8 characters,
  it sends the same as before). Colors and transparency apply to its whole group, and **Same for
  all** gives them to every control. The look is the same in every layout
- The **Background** page of the editor puts a color or a picture from the phone behind the
  controls. A picture can be dragged, pinched to zoom (up to 3 times) and darkened (up to 80%), and
  always covers the whole screen. The app keeps its own copy, so the original can be deleted. The
  background is the same in every layout

**Motion**, each switched on with its own button (steering wheel, pedals, crosshair), lit while on,
and depending on the sensors of the phone
- **Tilt steering:** turn the phone like a steering wheel to move the left stick
- **Tilt pedals:** tilt the top of the screen away for RT or towards you for LT, pressed further
  the more you tilt
- **Gyro aim:** turn the phone to move the right stick. With tilt steering on, only turning around
  the upright axis of the screen aims sideways; with tilt pedals on, aim moves left and right only

For steering and pedals, the way you hold the phone when switching them on is the centre. Tap
the cross button to set a new one.

**Live values:** a small box shows the position of the sticks and what the motion controls are
doing. **Show latency** under **Settings** adds the time from the phone to the receiver and back,
the average and the longest of the last 5 seconds; it needs a receiver which answers it. Drag it where you like. Double tap the round button on its right to lock it, so that touches
go through it to the controls below and the box turns faint, and double tap again to move it. It can be switched off under
**Settings**.

**Settings**, under the gear button, are remembered. For tilt:
- Invert steering
- Invert pedals, which swaps LT and RT

For gyro aim:
- Dead zone: how slow a turn is ignored
- Sensitivity, from 25% to 300%
- Invert left and right, or up and down
- What the gyro moves: the right stick, the left stick, or a button of your choice for each
  direction, held while you turn fast enough
- **Calibrate gyro:** with the phone resting on a table, measures and removes its drift

**Feedback and connection**
- Vibration from the game, its strength imitated by pulsing the phone's motor
- Wi-Fi or USB cable to the receiver, or Bluetooth without it
- Up to four phones at once, each shown its player number
- Four lights next to a USB or Wi-Fi icon:
  - one green: your player
  - that one blinking red: high latency, 50 ms or more on average
  - all blinking yellow: connecting or reconnecting
  - all blinking red: no answer from the PC or the Bluetooth device for 5 seconds (the app keeps
    trying), no free player, or nothing can be sent; the reason is next to **Connect** in the
    settings
- Tap the lights to connect, or to try again; hold them to disconnect
- Tap the Wi-Fi, USB or Bluetooth icon to change the connection, a running one is made again the
  new way
- A phone that drops out gets the same player back
- The PC address is remembered, the screen stays on, and everything is released when you leave
  the app

**Bluetooth** works differently from the other two connections:
- No vibration, player numbers or latency, as there is no receiver. The first light turns green
  when a device is connected
- The other device gets two sticks, a D-pad, the buttons including L3 and R3, and LT and RT, with
  everything the motion controls do
- Only games which support controllers respond to it
- The gamepad is there only while the app is in front, and it connects again when you come back
- Bluetooth keyboards and controllers connected to this phone may stop working meanwhile

### Requirements

- Android 5.0 (Lollipop) or later. Tested on an ASUS ROG Phone 7 with Android 15
- For Bluetooth: Android 9 or later, on a phone whose maker has left in the Bluetooth gamepad
  feature (HID device profile), and nothing below
- For Wi-Fi and USB: a Windows PC running the
  [receiver](https://github.com/zhoeryamh/virtual-joystick-receiver#requirements), which needs the
  ViGEmBus driver
- For Wi-Fi: the phone and the PC on the same network
- For USB: a data cable, **USB debugging** turned on, and `adb` on the PC

The app and the receiver should have the same version number.

### Setup

For Wi-Fi and USB:

1. On the PC, set up the receiver as its
   [README](https://github.com/zhoeryamh/virtual-joystick-receiver#setup) describes, and start it.
2. On the phone, download the APK from the
   [latest release](https://github.com/zhoeryamh/virtual-joystick-android/releases/latest), open
   it, and allow installation from that source when Android asks.
3. Connect:
   - **Wi-Fi:** tap the gear button, type the address the receiver shows and tap **Connect**.
     The address is remembered: from then on, a tap on the lights connects.
   - **USB:** turn on USB debugging, plug the phone into the PC and allow debugging. Tap the Wi-Fi
     icon so that it turns into the USB one, then tap the lights.
4. The lights blink yellow until the receiver answers, then one turns green: the first for player 1,
   the second for player 2 and so on.

For Bluetooth:

1. Install the app as above. If the two devices are already paired, unpair them on both first, or
   the other one may not see a controller.
2. Tap the connection icon until it shows Bluetooth, then open the settings, tap **Make visible**
   and allow **Nearby devices** and being visible.
3. On the other device, pair a new Bluetooth device and pick this phone.
4. If the first light does not turn green, tap **Choose device** and pick the other one. It is
   remembered: from then on, a tap on the lights connects.

On ROG phones, add the app to Armoury Crate to map the AirTriggers onto the on-screen buttons.

The release APK is a debug build, signed with a debug key. A build signed with another key will
not install over it, so uninstall the app first.

## The joystick library

A simple, **ready-to-use** custom view which emulates a joystick.

![Two joysticks of different sizes and colors](/misc/virtual-joystick-android.png?raw=true "Double Joystick with custom size and colors")

This fork is not published to a Maven repository. The `io.github.controlwear:virtualjoystick`
artifact comes from the original project and does not have the changes below. To use this version,
copy the `virtualjoystick` folder into your project and add:

```groovy
// settings.gradle
include ':virtualjoystick'

// build.gradle of your app
dependencies {
    implementation project(':virtualjoystick')
}
```

The minimum API level is 21.

### Changes from the original
- Gradle 8.9, Android Gradle plugin 8.6.1, compileSdk 35, and minSdk raised from 16 to 21
- The button follows only the finger that took hold of it
- `onMove` stops being called when a touch is cancelled, the view is detached, or the view is
  disabled while held
- JCenter and Bintray publishing removed

#### Gist
Here is a very simple snippets to use it. Just set the `onMoveListener` to retrieve its angle and strength.

```java
@Override
protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    setContentView(R.layout.activity_main);

    ...

    JoystickView joystick = (JoystickView) findViewById(R.id.joystickView);
    joystick.setOnMoveListener(new JoystickView.OnMoveListener() {
        @Override
        public void onMove(int angle, int strength) {
            // do whatever you want
        }
    });
}
```
The **angle** follow the rules of a simple **counter-clock** protractor. The **strength is percentage** of how far the button is **from the center to the border**.

![Alt text](/misc/virtual-joystick.png?raw=true "Explanation")

By default the **refresh rate** to get the data is **20/sec (every 50ms)**. If you want more or less just set the listener with one more parameters to set the refresh rate in milliseconds.
```java
joystick.setOnMoveListener(new JoystickView.OnMoveListener() { ... }, 17); // around 60/sec
```

#### Attributes

You can customize the joystick according to these attributes `JV_buttonImage`, `JV_buttonColor`, `JV_buttonSizeRatio`, `JV_borderColor`, `JV_borderAlpha`, `JV_borderWidth`, `JV_backgroundColor`, `JV_backgroundSizeRatio`, `JV_fixedCenter`, `JV_autoReCenterButton`, `JV_buttonStickToBorder`, `JV_enabled` and `JV_buttonDirection`

If you specified `JV_buttonImage` you don't need `JV_buttonColor`

Here is an example for your layout resources:
```xml
<io.github.controlwear.virtual.joystick.android.JoystickView
    xmlns:custom="http://schemas.android.com/apk/res-auto"
    android:layout_width="wrap_content"
    android:layout_height="wrap_content"
    custom:JV_buttonColor="#FF6E40"
    custom:JV_buttonSizeRatio="15%"
    custom:JV_borderColor="#00796B"
    custom:JV_backgroundColor="#009688"
    custom:JV_borderWidth="4dp"
    custom:JV_fixedCenter="false"/>
```
##### Image
If you want a more customized joystick, you can use `JV_buttonImage` and the regular `background` attributes to specify drawables. The images will be automatically resized.

```xml
<io.github.controlwear.virtual.joystick.android.JoystickView
    xmlns:custom="http://schemas.android.com/apk/res-auto"
    android:layout_width="wrap_content"
    android:layout_height="wrap_content"
    android:background="@drawable/joystick_base_blue"
    custom:JV_buttonImage="@drawable/ball_pink"/>
```

![Alt text](/misc/android-virtual-joystick-custom-image.png?raw=true "Left joystick with custom image")

##### SizeRatio
We can change the default size of the button and background.
The size is calculated as a percentage of the total width/height.

By default, the button is 25% (0.25) and the background 75% (0.75), as the first screenshot above.

If the total (background + button) is above 1.0, the button will probably be a bit cut when on the border.

```xml
<...
    custom:JV_buttonSizeRatio="50%"
    custom:JV_backgroundSizeRatio="10%"/>

```

```java
joystick.setBackgroundSizeRatio(0.5);
joystick.setButtonSizeRatio(0.1);
```

_The background size is not working for a custom picture._

##### FixedCenter or Not? (and auto re-center)
If you don’t set up this parameter, it will be FixedCenter by default, which is the regular behavior.

However, sometimes, it is convenient to have an auto-defined center which will be defined each time you touch down the screen with your finger (center position will be limited inside the JoystickView’s width/height).
As every parameter you can set it up in xml (as above) or in Java:
```java
joystick.setFixedCenter(false); // set up auto-define center
```

UnfixedCenter (set to false) is particularly convenient when the user can’t (or doesn’t want to) see the screen (e.g. a drone's controller).

We can also remove the automatically re-centered button, just set it to false.
```java
joystick.setAutoReCenterButton(false);
```
_(The behavior is a bit weird if we set remove both the FixedCenter and the AutoReCenter.)_

##### Enabled
By default the joystick is enabled (set to True), but you can disable it either in xml or Java. Then, the button will stop moving and `onMove()` won’t be called anymore.
```java
joystick.setEnabled(false); // disabled the joystick
joystick.isEnabled(); // return enabled state
```

##### ButtonDirection
By default the button can move in both direction X,Y (regular behavior), but we can limit the movement through one axe horizontal or vertical.
```xml
<...
    custom:JV_buttonDirection="horizontal"/>
```
In the layout file (xml), this option can be set to `horizontal`, `vertical` or `both`.

We can also set this option in the Java file by setting an integer value:
- any negative value (e.g. -1) for the horizontal axe
- any positive value (e.g. 1) for the vertical axe
- zero (0) for both (which is the default option)

```java
joystick.setButtonDirection(1); // vertical
```

#### Wearable
If you use this library in Wearable app, you will probably disable the Swipe-To-Dismiss Gesture and implement the Long Press to Dismiss Pattern, which could be a problem for a Joystick Pattern (because we usually let the user touch the joystick as long as she/he wants), in that case you can set another convenient listener: `OnMultipleLongPressListener` which will be invoked only with multiple pointers (at least two fingers) instead of one.
```java
joystick.setOnMultiLongPressListener(new JoystickView.OnMultipleLongPressListener() {
    @Override
    public void onMultipleLongPress() {
        ... // eg. mDismissOverlay.show();
    }
});
```

## Building from source

You need JDK 17 or 21 and Android SDK platform 35. Set `JAVA_HOME` and `ANDROID_HOME`, then run
(`gradlew.bat` on Windows):

```
./gradlew :demo:installDebug                 # install the app on a connected phone
./gradlew :demo:assembleDebug                # or only build demo/build/outputs/apk/debug/demo-debug.apk
./gradlew :demo:testDebugUnitTest            # test the app
./gradlew :virtualjoystick:assembleRelease   # the library (AAR)
```

The app is the `demo` module, the library the `virtualjoystick` module.

## Contributing

If you would like to contribute code, fork the repository and send a pull request. Please follow
the existing conventions and style, to keep the code as readable as possible.

## Credits

### Original library

The joystick view is [controlwear/virtual-joystick-android](https://github.com/controlwear/virtual-joystick-android),
created by Damien Brun. In the author's words: _"I created this very simple library as a learning
process and I have been inspired by this project
[JoystickView](https://github.com/zerokol/JoystickView) (the author is a genius!)"_

### Original authors

**virtual-joystick-android** is an open source project created by <a href="https://github.com/makowildcat" class="user-mention">@makowildcat</a> (mostly spare time) and partially funded by [Black Artick](http://blackartick.com/) and [NSERC](http://www.nserc-crsng.gc.ca/index_eng.asp).

Also, thanks to <a href="https://github.com/Bernix01" class="user-mention">Bernix01</a>, <a href="https://github.com/teancake" class="user-mention">teancake</a>, <a href="https://github.com/Spettacolo83" class="user-mention">Spettacolo83</a>, <a href="https://github.com/djjaysmith" class="user-mention">djjaysmith</a>, <a href="https://github.com/jaybkim1" class="user-mention">jaybkim1</a>, <a href="https://github.com/sikrinick" class="user-mention">sikrinick</a>, <a href="https://github.com/AlexandrDavydov" class="user-mention">AlexandrDavydov</a>, <a href="https://github.com/indrek-koue" class="user-mention">indrek-koue</a>, <a href="https://github.com/QitmentX7" class="user-mention">QitmentX7</a>, <a href="https://github.com/esplemea" class="user-mention">esplemea</a>, <a href="https://github.com/FenixGit" class="user-mention">FenixGit</a>, <a href="https://github.com/AlexanderShniperson" class="user-mention">AlexanderShniperson</a>
and <a href="https://github.com/GijsGoudzwaard" class="user-mention">GijsGoudzwaard</a> for contributing.

### Libraries and tools

The app uses the joystick library above and Android's own APIs, with no other third-party library.

| Used for | Project | License |
|---|---|---|
| Building | [Gradle](https://gradle.org/) 8.9 | Apache 2.0 |
| Building | [Android Gradle plugin](https://developer.android.com/build) 8.6.1 | Apache 2.0 |
| Tests only | [JUnit](https://junit.org/junit4/) 4.13.2 | Eclipse Public License 1.0 |

The libraries of the PC side are listed in the
[receiver's credits](https://github.com/zhoeryamh/virtual-joystick-receiver#credits).

## License

Apache License 2.0, as the original project. See [LICENSE](LICENSE).
