package com.axon.axoncardreader;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.ActionBar;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.app.ProgressDialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.hardware.Camera;
import android.os.AsyncTask;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.Environment;
import android.os.Handler;
import android.os.Message;
import android.os.SystemClock;
import android.speech.tts.TextToSpeech;
import android.support.annotation.NonNull;
import android.support.design.widget.Snackbar;
import android.support.v4.app.ActivityCompat;
import android.support.v7.app.AppCompatActivity;
import android.util.Log;
import android.view.GestureDetector;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.gms.common.ConnectionResult;
import com.google.android.gms.common.GoogleApiAvailability;
import com.axon.axoncardreader.ui.camera.CameraSource;
import com.axon.axoncardreader.ui.camera.CameraSourcePreview;
import com.axon.axoncardreader.ui.camera.GraphicOverlay;
import com.google.android.gms.vision.text.TextBlock;
import com.google.android.gms.vision.text.TextRecognizer;

import java.io.File;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Activity for the Ocr Detecting app.  This app detects text and displays the value with the
 * rear facing camera. During detection overlay graphics are drawn to indicate the position,
 * size, and contents of each TextBlock.
 */

public final class OcrCaptureActivity extends AppCompatActivity {

    ListView listView;
    CustomAdapter adapter;
    List<String> codesList = null;
    boolean acceptToZoom = false;
    /*
    * Update UI from Controller Thread
    * */
    Handler updateUIHandler = null;

    private final static int MConnectedTrue = 10;
    private final static int MConnectedFalse = 11;
    private final static int MUpdateListView = 12;

    Controller controller = null;
    Timer timer = null;

    /*
    * Variables or State to control
    * Connected, OverTimer, Read Pin and Seri success, JustReceivedHardwareSignal
    * Control Timer: TurnOn and TurnOff
    * */
    public static boolean connected = false;
    public static boolean overTimer = false;
    public static boolean readSuccess = false;
    public static boolean justReceived = false;
    public static boolean timerSwitch = false; // false: turn off, true: turn on

    /*
    * Variables for filter noise
    * */
    public static List<String> Pins =  new ArrayList<String>();
    public static List<String> Seris = new ArrayList<String>();
    public static List<Integer> PinRepeatTimes = new ArrayList<Integer>();
    public static List<Integer> SeriRepeatTimes = new ArrayList<Integer>();
    public static String Pin = "";
    public static String Seri = "";
    public static String PinOLD = "";
    public static String SeriOLD = "";


    /*
    * Bluetooth connect
    * */
    private static final int REQUEST_CONNECT_DEVICE_INSECURE = 2;
    private ProgressDialog progress;
    BluetoothAdapter mBluetoothAdapter = null;
    BluetoothSocket mBluetoothSocket = null;
    private boolean isBtConnected = false;
    ListeningThread listeningThread = null;
    static final UUID myUUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");

    // thinhdb implement "writing data" ability of app
    private String fileName = "data.txt";
    private String folderName = "Bin";
    public static File myExternalFile;
    // thinhdb

    private static final String TAG = "OcrCaptureActivity";

    // Intent request code to handle updating play services if needed.
    private static final int RC_HANDLE_GMS = 9001;

    // Permission request codes need to be < 256
    private static final int RC_HANDLE_CAMERA_PERM = 2;

    // Constants used to pass extra data in the intent
    public static final String AutoFocus = "AutoFocus";
    public static final String UseFlash = "UseFlash";

    private CameraSource cameraSource;
    private CameraSourcePreview preview;
    private GraphicOverlay<OcrGraphic> graphicOverlay;

    ZoomTask zoomTask = null;

    /**
     * Initializes the UI and creates the detector pipeline.
     */
    @Override
    public void onCreate(Bundle bundle) {

        super.onCreate(bundle);
        setContentView(R.layout.axon_capture);

        setStatus("Disconnect to hardware");
        /*
        android.support.v7.app.ActionBar actionBar = getSupportActionBar();
        actionBar.setTitle("abc");
        */

        String[] data = new String[]{"","",""};
        codesList = new ArrayList<String>(Arrays.asList(data));
        listView = (ListView)findViewById(R.id.listView);
        listView.setDivider(null);
        listView.setDividerHeight(0);
        adapter =  new CustomAdapter(this,codesList);
        listView.setAdapter(adapter);

        // Initialize Handler.
        createUpdateUiHandler();


        // Get local Bluetooth adapter
        mBluetoothAdapter = BluetoothAdapter.getDefaultAdapter();

        // If the adapter is null, then Bluetooth is not supported
        if (mBluetoothAdapter == null) {
            Toast.makeText(this, "Bluetooth is not available", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        preview = (CameraSourcePreview) findViewById(R.id.preview);
        graphicOverlay = (GraphicOverlay<OcrGraphic>) findViewById(R.id.graphicOverlay);
        //zoomFactor = (TextView) findViewById(R.id.ZoomFactor);

        // Set good defaults for capturing text.
        boolean autoFocus = true;
        boolean useFlash = false;

        // Check for the camera permission before accessing the camera.  If the
        // permission is not granted yet, request permission.
        int rc = ActivityCompat.checkSelfPermission(this, Manifest.permission.CAMERA);
        if (rc == PackageManager.PERMISSION_GRANTED) {
            createCameraSource(autoFocus, useFlash);
        } else {
            requestCameraPermission();
        }

        // thinhdb
        if (!isExternalStorageAvailable() || isExternalStorageReadOnly()) {
        }
        else {
            File[] fay = getExternalFilesDirs(folderName);
            String path = fay[1].getAbsolutePath();
            myExternalFile = new File(path, fileName);
            if(!myExternalFile.exists()){
                DateFormat df = new SimpleDateFormat("yyyy.MM.dd 'at' HH:mm:ss z");
                String date = df.format(Calendar.getInstance().getTime());
                try {
                    FileOutputStream fos = new FileOutputStream(myExternalFile);
                    fos.write((date+"\n").getBytes());
                    fos.close();
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
        }

        controller = new Controller();
        timer = new Timer();
        controller.start();
        timer.start();
    }

    /**
     * Handles the requesting of the camera permission.  This includes
     * showing a "Snackbar" message of why the permission is needed then
     * sending the request.
     */
    private void requestCameraPermission() {
        Log.w(TAG, "Camera permission is not granted. Requesting permission");

        final String[] permissions = new String[]{Manifest.permission.CAMERA};

        if (!ActivityCompat.shouldShowRequestPermissionRationale(this,
                Manifest.permission.CAMERA)) {
            ActivityCompat.requestPermissions(this, permissions, RC_HANDLE_CAMERA_PERM);
            return;
        }

        final Activity thisActivity = this;

        View.OnClickListener listener = new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                ActivityCompat.requestPermissions(thisActivity, permissions,
                        RC_HANDLE_CAMERA_PERM);
            }
        };

        Snackbar.make(graphicOverlay, R.string.permission_camera_rationale,
                Snackbar.LENGTH_INDEFINITE)
                .setAction(R.string.ok, listener)
                .show();
    }


    /**
     * Creates and starts the camera.  Note that this uses a higher resolution in comparison
     * to other detection examples to enable the ocr detector to detect small text samples
     * at long distances.
     *
     * Suppressing InlinedApi since there is a check that the minimum version is met before using
     * the constant.
     */
    @SuppressLint("InlinedApi")
    private void createCameraSource(boolean autoFocus, boolean useFlash) {
        Context context = getApplicationContext();

        // A text recognizer is created to find text.  An associated multi-processor instance
        // is set to receive the text recognition results, track the text, and maintain
        // graphics for each text block on screen.  The factory is used by the multi-processor to
        // create a separate tracker instance for each text block.
        TextRecognizer textRecognizer = new TextRecognizer.Builder(context).build();
        textRecognizer.setProcessor(new OcrDetectorProcessor(graphicOverlay));

        if (!textRecognizer.isOperational()) {
            // Note: The first time that an app using a Vision API is installed on a
            // device, GMS will download a native libraries to the device in order to do detection.
            // Usually this completes before the app is run for the first time.  But if that
            // download has not yet completed, then the above call will not detect any text,
            // barcodes, or faces.
            //
            // isOperational() can be used to check if the required native libraries are currently
            // available.  The detectors will automatically become operational once the library
            // downloads complete on device.
            Log.w(TAG, "Detector dependencies are not yet available.");

            // Check for low storage.  If there is low storage, the native library will not be
            // downloaded, so detection will not become operational.
            IntentFilter lowstorageFilter = new IntentFilter(Intent.ACTION_DEVICE_STORAGE_LOW);
            boolean hasLowStorage = registerReceiver(null, lowstorageFilter) != null;

            if (hasLowStorage) {
                Toast.makeText(this, R.string.low_storage_error, Toast.LENGTH_LONG).show();
                Log.w(TAG, getString(R.string.low_storage_error));
            }
        }

        // Creates and starts the camera.  Note that this uses a higher resolution in comparison
        // to other detection examples to enable the text recognizer to detect small pieces of text.
        cameraSource =
                new CameraSource.Builder(getApplicationContext(), textRecognizer)
                        .setFacing(CameraSource.CAMERA_FACING_BACK)
                        .setRequestedPreviewSize(1280, 1024)
                        .setRequestedFps(2.0f)
                        .setFlashMode(useFlash ? Camera.Parameters.FLASH_MODE_TORCH : null)
                        .setFocusMode(autoFocus ? Camera.Parameters.FOCUS_MODE_CONTINUOUS_VIDEO : null)
                        .build();

        //int i = cameraSource.doZoom(5.5f);
        //zoomFactor.setText(String.valueOf(i));


    }

    @Override
    public void onStart(){
        super.onStart();
        if (!mBluetoothAdapter.isEnabled()) {
            Intent enableIntent = new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE);
            startActivityForResult(enableIntent, 3);
            // Otherwise, setup the chat session
        }
    }
    /**
     * Restarts the camera.
     */
    @Override
    protected void onResume() {
        super.onResume();
        startCameraSource();
        if(acceptToZoom == false){
            acceptToZoom = true;
        }
        else{
            // start zoom task
            Log.e("thindb2","dozdoom");
            zoomTask = new ZoomTask();
            zoomTask.execute();
        }
    }

    @Override
    protected void onRestart() {

        super.onRestart();

    }
    /**
     * Stops the camera.
     */
    @Override
    protected void onPause() {
        super.onPause();
        if (preview != null) {
            preview.stop();
        }
    }

    /**
     * Releases the resources associated with the camera source, the associated detectors, and the
     * rest of the processing pipeline.
     */
    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (preview != null) {
            preview.release();
        }
    }

    /**
     * Callback for the result from requesting permissions. This method
     * is invoked for every call on {@link #requestPermissions(String[], int)}.
     * <p>
     * <strong>Note:</strong> It is possible that the permissions request interaction
     * with the user is interrupted. In this case you will receive empty permissions
     * and results arrays which should be treated as a cancellation.
     * </p>
     *
     * @param requestCode  The request code passed in {@link #requestPermissions(String[], int)}.
     * @param permissions  The requested permissions. Never null.
     * @param grantResults The grant results for the corresponding permissions
     *                     which is either {@link PackageManager#PERMISSION_GRANTED}
     *                     or {@link PackageManager#PERMISSION_DENIED}. Never null.
     * @see #requestPermissions(String[], int)
     */
    @Override
    public void onRequestPermissionsResult(int requestCode,
                                           @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        if (requestCode != RC_HANDLE_CAMERA_PERM) {
            Log.d(TAG, "Got unexpected permission result: " + requestCode);
            super.onRequestPermissionsResult(requestCode, permissions, grantResults);
            return;
        }

        if (grantResults.length != 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            Log.d(TAG, "Camera permission granted - initialize the camera source");
            // we have permission, so create the camerasource
            boolean autoFocus = getIntent().getBooleanExtra(AutoFocus,true);
            boolean useFlash = getIntent().getBooleanExtra(UseFlash, false);
            createCameraSource(autoFocus, useFlash);
            return;
        }

        Log.e(TAG, "Permission not granted: results len = " + grantResults.length +
                " Result code = " + (grantResults.length > 0 ? grantResults[0] : "(empty)"));

        DialogInterface.OnClickListener listener = new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface dialog, int id) {
                finish();
            }
        };

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Multitracker sample")
                .setMessage(R.string.no_camera_permission)
                .setPositiveButton(R.string.ok, listener)
                .show();
    }

    /**
     * Starts or restarts the camera source, if it exists.  If the camera source doesn't exist yet
     * (e.g., because onResume was called before the camera source was created), this will be called
     * again when the camera source is created.
     */
    private void startCameraSource() throws SecurityException {
        // check that the device has play services available.
        int code = GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(
                getApplicationContext());
        if (code != ConnectionResult.SUCCESS) {
            Dialog dlg =
                    GoogleApiAvailability.getInstance().getErrorDialog(this, code, RC_HANDLE_GMS);
            dlg.show();
        }

        if (cameraSource != null) {
            try {
                preview.start(cameraSource, graphicOverlay);
            } catch (IOException e) {
                Log.e(TAG, "Unable to start camera source.", e);
                cameraSource.release();
                cameraSource = null;
            }
        }
    }

    private class ZoomTask extends AsyncTask<String, Void, String>{


        @Override
        protected String doInBackground(String... strings) {
            while(true){
                SystemClock.sleep(4000);
                Log.e("ZoomTask ", "inside loop");
                if(cameraSource != null){
                    cameraSource.doZoom(7.2f);
                    break;
                }
            }
            return null;
        }
    }

    //thinhdb
    private static boolean isExternalStorageReadOnly() {
        String extStorageState = Environment.getExternalStorageState();
        if (Environment.MEDIA_MOUNTED_READ_ONLY.equals(extStorageState)) {
            return true;
        }
        return false;
    }

    private static boolean isExternalStorageAvailable() {
        String extStorageState = Environment.getExternalStorageState();
        Log.e("extStorageState: ", extStorageState);
        if (Environment.MEDIA_MOUNTED.equals(extStorageState)) {
            return true;
        }
        return false;
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu){
        MenuInflater menuInflater = getMenuInflater();
        menuInflater.inflate(R.menu.custome_menu, menu);

        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item){
        int res_id = item.getItemId();
        if(res_id == R.id.action_refresh_data){
            DateFormat df = new SimpleDateFormat("yyyy.MM.dd 'at' HH:mm:ss z");
            String date = df.format(Calendar.getInstance().getTime());

            try {
                FileOutputStream fos = new FileOutputStream(myExternalFile);
                fos.write((date + "\n").getBytes());
                fos.close();
                Toast.makeText(getApplicationContext(),"Already Refresh Data File", Toast.LENGTH_LONG).show();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }

        if(res_id == R.id.action_bluetooth_connect){
            Intent serverIntent = null;
            serverIntent = new Intent(this, DeviceListActivity.class);
            startActivityForResult(serverIntent, REQUEST_CONNECT_DEVICE_INSECURE);
        }

        return true;
    }

    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        if(resultCode == Activity.RESULT_OK && requestCode == REQUEST_CONNECT_DEVICE_INSECURE){
            String address = data.getExtras().getString(DeviceListActivity.EXTRA_DEVICE_ADDRESS);
            new ConnectBT(address).execute();

        }
    }

    private class ConnectBT extends AsyncTask<Void , Void, Void>  // UI thread
    {
        private boolean ConnectSuccess = true; //if it's here, it's almost connected
        private String address = "";
        ConnectBT(String add){
            address = add;
        }

        @Override
        protected void onPreExecute()
        {
            progress = ProgressDialog.show(OcrCaptureActivity.this, "Connecting...", "Please wait!!!");  //show a progress dialog
        }

        @Override
        protected Void doInBackground(Void... devices) //while the progress dialog is shown, the connection is done in background
        {
            try
            {
                if (mBluetoothSocket == null || !isBtConnected)
                {
                    mBluetoothAdapter = BluetoothAdapter.getDefaultAdapter();//get the mobile bluetooth device
                    BluetoothDevice dispositivo = mBluetoothAdapter.getRemoteDevice(address);//connects to the device's address and checks if it's available
                    mBluetoothSocket = dispositivo.createInsecureRfcommSocketToServiceRecord(myUUID);//create a RFCOMM (SPP) connection
                    BluetoothAdapter.getDefaultAdapter().cancelDiscovery();
                    mBluetoothSocket.connect();//start connection
                }
            }
            catch (IOException e)
            {
                ConnectSuccess = false;//if the try failed, you can check the exception here
            }
            return null;
        }
        @Override
        protected void onPostExecute(Void result) //after the doInBackground, it checks if everything went fine
        {
            super.onPostExecute(result);

            if (!ConnectSuccess)
            {

                connected = false;
                msg("Connection failed. Is it turned on? Let's check and try again.");
            }
            else
            {

                Message message = new Message();
                message.what = MConnectedTrue;
                updateUIHandler.sendMessage(message);
                msg("Connected.");
                isBtConnected = true;
                connected = true;
                listeningThread = new ListeningThread(mBluetoothSocket);
                listeningThread.start();
            }
            progress.dismiss();
        }
    }

    /*
     * This is thread for handling incoming data
     * */
    private class ListeningThread extends Thread{
        private InputStream mInStream;

        public ListeningThread(BluetoothSocket socket){
            try {
                mInStream = socket.getInputStream();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }

        public void run(){
            int mess;
            while(true){
                if(isBtConnected == true){
                    try{
                        // Read from the InputStream
                        mess = mInStream.read();
                        justReceived = true;
                    } catch (IOException e) {
                        Message message = new Message();
                        message.what = MConnectedFalse;
                        updateUIHandler.sendMessage(message);
                        connected = false;
                        mBluetoothSocket = null;
                        isBtConnected = false;
                        e.printStackTrace();
                        break;
                    }
                }
            }
        }
    }

    /*
    * This is Timer Class
    * */
    private class Timer extends Thread{
        public void run(){
            long currentTime = 0;
            long startTime = 0;
            while(true){
                //------------
                if(timerSwitch == true){
                    startTime = System.currentTimeMillis();
                    while(timerSwitch == true){
                        currentTime = System.currentTimeMillis();
                        if((currentTime-startTime) > 10000){
                            overTimer = true;
                            timerSwitch = false;
                            break;
                        }
                        try {
                            Thread.sleep(200);
                        } catch (InterruptedException e) {
                            e.printStackTrace();
                        }
                    }
                }
                //------------
                try {
                    Thread.sleep(200);
                } catch (InterruptedException e) {
                    e.printStackTrace();
                }
            }
        }
    }

    /*
    * This is object to process flowing task:
    * - Review variable or state: Connected, OverTimer, Read Pin and Seri success, JustReceivedHardwareSignal
    * to action:
    * - write to file
    * - check mess from hardware to start timer
    *   if timer is over threshold, send error signal to hardware.
    *   And turn on flag to clear Pins, Series, Pin and Seri
    * - send next signal to hardware
    *  Connected == true
    *       if (UI != Connected)
    *           UI = Connected
    *       if (Just..Signal == true)
    *           Turn On Timer
    *           Just..Signal = false
    *       if (Read Pin and Seri success == true)
    *           Turn Off Timer
    *           write to file
    *           Clear Pin, Seri, Pins, Series
    *           Send "next" to hardware
    *           Read Pin and Seri success = false
    *       if (OverTimer == true)
    *           Send "error" to hardware
    *           Clear Pin, Seri, Pins, Series
    *  Connected == flase
    *
    *
    *  -- new algorithm
    *  Connected == true
    *       readSuccess == true
    *           1 readSuccess = false
    *           2 turn off Timer, set OverTimer = false
    *           3 justReceived = false
    *           write to file - then clear
    *           send next to hardware
    *       else
    *           OverTime == true
    *               1. readSuccess = false
    *               2. turn off Timer, set OverTimer = flase
    *               3. justReceived = false
    *               send error to hardware
    *       justReceived == true
    *           justReceived = false
    *           timerSwitch = false
    * */
    private class Controller extends Thread
    {
        Message message;
        public void run()
        {
            while(true)
            {
                /*
                //********************************************************************************************************
                if(connected == true){
                    if(justReceived == true){
                        justReceived = false;
                        timerSwitch = true;
                    }
                    if(readSuccess == true){
                        readSuccess = false;
                        timerSwitch = false;
                        overTimer = false;
                        writeToFile();
                        clear();
                        sendNextCommand();//-------------------------------------------------
                        message = new Message();
                        message.what = MSendNextCommand;
                        updateUIHandler.sendMessage(message);
                    }
                    if(overTimer == true){
                        overTimer = false;
                        sendErrorAlarm();//-------------------------------------------------
                        message = new Message();
                        message.what = MSendErorAlarm;
                        updateUIHandler.sendMessage(message);
                        clear();
                    }
                }
                else {
                    message = new Message();
                    message.what = MConnectedFalse;
                    updateUIHandler.sendMessage(message);
                }
                try {
                    Thread.sleep(500);
                } catch (InterruptedException e) {
                    e.printStackTrace();
                }
                //********************************************************************************************************
                */



                /*
                * New algorithm
                 *-- new algorithm
                 *  Connected == true
                 *       readSuccess == true
                 *           1 readSuccess = false
                 *           2 turn off Timer, set OverTimer = false
                 *           3 justReceived = false
                 *           write to file - then clear
                 *           send next to hardware
                 *       else
                 *           OverTime == true
                 *               1. readSuccess = false
                 *               2. turn off Timer, set OverTimer = flase
                 *               3. justReceived = false
                 *               send error to hardware
                 *       justReceived == true
                 *           justReceived = false
                 *           timerSwitch = true
                * */

                //------------------------------------------------------------=======================================
                //updateUI();
                if(connected == true) {
                    if (justReceived == true) {
                        // reset variables, state,turn on timer and clear Pin, Pins, Seri, Series
                        readSuccess = false;
                        overTimer = false;
                        timerSwitch = true;
                        clear();
                        //loop to process new card

                        while (true) {
                            //updateUI();
                            if (readSuccess == true) {
                                writeToFile();
                                message = new Message();
                                message.what = MUpdateListView;
                                updateUIHandler.sendMessage(message);
                                //clear();
                                readSuccess = false;
                                timerSwitch = false;
                                overTimer = false;
                                sendNextCommand();
                                break;
                            } else {
                                if (overTimer == true) {
                                    clear();
                                    readSuccess = false;
                                    timerSwitch = false;
                                    overTimer = false;
                                    sendErrorAlarm();
                                    break;
                                }
                            }
                            // delay
                            try {
                                Thread.sleep(500);
                            } catch (InterruptedException e) {
                                e.printStackTrace();
                            }
                        }
                        justReceived = false;
                    }
                }
                try {
                    Thread.sleep(500);
                } catch (InterruptedException e) {
                    e.printStackTrace();
                }
                //------------------------------------------------------------=======================================

            }// end while
        }// end run()
    }// end thread define

    // fast way to call Toast
    private void msg(String s)
    {
        Toast.makeText(getApplicationContext(),s,Toast.LENGTH_LONG).show();
    }

    // support function: write Pin and Seri to data file
    private void writeToFile(){
        try {
            FileWriter fw = new FileWriter(myExternalFile, true);
            fw.append(Pin + "\t" + Seri + "\n");
            fw.close();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
    private void clear(){
        Pin = "";
        Seri = "";
        Pins.clear();
        Seris.clear();
        PinRepeatTimes.clear();
        SeriRepeatTimes.clear();
    }

    // support function: send next command to hardware
    private void sendNextCommand(){
        if(mBluetoothSocket != null){
            try {
                mBluetoothSocket.getOutputStream().write("1".toString().getBytes());
            } catch (IOException e) {
                e.printStackTrace();
                connected = false;
                mBluetoothSocket = null;
                isBtConnected = false;
            }
        }
    }
    // support function: send error alarm to hardware
    private void sendErrorAlarm(){
        if(mBluetoothSocket != null){
            try {
                mBluetoothSocket.getOutputStream().write("0".toString().getBytes());
            } catch (IOException e) {
                e.printStackTrace();
                connected = false;
                mBluetoothSocket = null;
                isBtConnected = false;
            }
        }
    }

    // support function: update UI
    private void updateUI(){
        Message mess = null;

    }

    private final void setStatus(String subTitle) {
        android.support.v7.app.ActionBar actionBar = getSupportActionBar();
        actionBar.setSubtitle(subTitle);
    }

    // support function: create UIHandler Object
    private void createUpdateUiHandler()
    {
        if(updateUIHandler == null)
        {
            updateUIHandler = new Handler(){
                long currentTime = 0;
                long startTime = 0;
                @Override
                public void handleMessage(Message msg){
                    if(msg.what == MUpdateListView){
                        codesList.add(Pin + "\t" + Seri);
                        adapter.notifyDataSetChanged();
                        listView.smoothScrollToPosition(adapter.getCount()-1);

                    }
                    if(msg.what == MConnectedFalse){
                        setStatus("Disconnect to hardware");
                    }
                    if(msg.what == MConnectedTrue){
                        setStatus("Connected to hardware");
                    }
                }
            };
        }
    }
    //thinhdb
}
