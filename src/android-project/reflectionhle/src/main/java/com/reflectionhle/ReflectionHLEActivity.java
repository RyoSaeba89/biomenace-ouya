package com.reflectionhle;

import org.libsdl.app.SDLActivity;
import android.view.View;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.AssetManager;
import android.content.Context;
import android.media.AudioManager;
import android.os.Bundle;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import android.Manifest;
import android.net.Uri;
import android.provider.Settings;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.InputStream;
import java.io.OutputStream;

public class ReflectionHLEActivity extends SDLActivity implements ActivityCompat.OnRequestPermissionsResultCallback {

	private final int[] requestNotif = new int[1];
	private final Object alertNotif = new Object();

	// Bundled Bio Menace freeware data (all 3 episodes), installed on first launch so
	// the ReflectionHLE launcher auto-detects them without any manual folder selection.
	private static final String BUNDLED_ASSET_DIR = "gamedata/biomenace";
	private static final String BUNDLED_INSTALL_SUBDIR = "biomenace"; // under user_gameinsts
	private static final String[] BUNDLED_GAMEVERS = { "bm1v11f", "bm2v11f", "bm3v11f" };

	// Keep a strong reference so the focus grant isn't lost.
	private final AudioManager.OnAudioFocusChangeListener mAudioFocusListener =
		new AudioManager.OnAudioFocusChangeListener() {
			@Override public void onAudioFocusChange(int focusChange) { }
		};

	// Boot straight into Bio Menace (episode 1 freeware) with no launcher / no user input.
	// To boot a different episode, change "bm1v11f" to "bm2v11f" or "bm3v11f".
	@Override
	protected String[] getArguments() {
		return new String[] { "-gamever", "bm1v11f" };
	}

	@Override
	protected void onCreate(Bundle savedInstanceState) {
		// Must run before super.onCreate(), which loads the native libs and starts
		// the SDL/native main thread that reads these files during startup.
		try {
			installBundledGameData();
		} catch (Exception e) {
			e.printStackTrace();
		}
		// Route the hardware volume keys to the media stream.
		setVolumeControlStream(AudioManager.STREAM_MUSIC);
		super.onCreate(savedInstanceState);
	}

	// Without an explicit audio-focus request, Android keeps the app's audio ducked
	// (very quiet) — the root cause of the faint sound on the Ouya. Grab focus on
	// resume and whenever the window (re)gains focus.
	private void acquireAudioFocus() {
		AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
		if (am != null) {
			am.requestAudioFocus(mAudioFocusListener, AudioManager.STREAM_MUSIC,
			                     AudioManager.AUDIOFOCUS_GAIN);
		}
	}

	@Override
	protected void onResume() {
		super.onResume();
		acquireAudioFocus();
	}

	@Override
	public void onWindowFocusChanged(boolean hasFocus) {
		super.onWindowFocusChanged(hasFocus);
		if (hasFocus) {
			acquireAudioFocus();
		}
	}

	private void installBundledGameData() throws java.io.IOException {
		File extFiles = getExternalFilesDir(null); // == SDL_AndroidGetExternalStoragePath()
		if (extFiles == null)
			return;

		File appData = new File(extFiles, "appdata");
		File gameDir = new File(extFiles, "user_gameinsts/" + BUNDLED_INSTALL_SUBDIR);
		appData.mkdirs();

		File marker = new File(gameDir, ".installed");
		if (!marker.exists()) {
			gameDir.mkdirs();
			AssetManager am = getAssets();
			String[] files = am.list(BUNDLED_ASSET_DIR);
			if (files != null) {
				byte[] buf = new byte[65536];
				for (String f : files) {
					InputStream in = am.open(BUNDLED_ASSET_DIR + "/" + f);
					OutputStream out = new FileOutputStream(new File(gameDir, f));
					int n;
					while ((n = in.read(buf)) > 0)
						out.write(buf, 0, n);
					out.close();
					in.close();
				}
			}
			new FileOutputStream(marker).close();
		}

		// Pointer files read by BEL_Cross_* at startup: "<rootPathKey> <relpath>"
		for (String ver : BUNDLED_GAMEVERS) {
			File ptr = new File(appData, ver + ".txt");
			if (!ptr.exists()) {
				FileWriter w = new FileWriter(ptr);
				w.write("appgameinsts " + BUNDLED_INSTALL_SUBDIR + "\n");
				w.close();
			}
		}
	}

	class PermissionRequestExplanation implements Runnable {
		@Override
		public void run() {
			AlertDialog.Builder builder = new AlertDialog.Builder(mSingleton);
			builder.setMessage("Thanks for your interest in ReflectionHLE. Allowing access to shared storage should let you select a supported game installation from more locations.");
			builder.setTitle("Access to shared storage requested");
			builder.setNeutralButton("Continue", new DialogInterface.OnClickListener() {
				public void onClick(DialogInterface dialog, int id) {
					synchronized (alertNotif) {
						alertNotif.notify();
					}
				}
			});
			builder.setOnDismissListener(new DialogInterface.OnDismissListener() {
				public void onDismiss(final DialogInterface dialog) {
					synchronized (alertNotif) {
						alertNotif.notify();
					}
				}
			});

			AlertDialog dialog = builder.create();
			dialog.show();
		}
	}

	private void waitForUIThread(Object notif) {
		synchronized (notif) {
			try {
				notif.wait();
			} catch (InterruptedException ex) {
				ex.printStackTrace();
			}
		}
	}

	public int requestReadExternalStoragePermission() {
		if (android.os.Build.VERSION.SDK_INT >= 30) {
			if (!android.os.Environment.isExternalStorageManager()) {
				if (ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.MANAGE_EXTERNAL_STORAGE)) {
					runOnUiThread(new PermissionRequestExplanation());
					// Wait for onClick from dialog button
					waitForUIThread(alertNotif);
				}

				try {
					Intent intent = new Intent();
					intent.setAction(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
					Uri uri = Uri.fromParts("package", this.getPackageName(), null);
					intent.setData(uri);
					startActivity(intent);
				} catch (Exception e) {
					Intent intent = new Intent();
					intent.setAction(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION);
					startActivity(intent);
				}
			}
		} else if (android.os.Build.VERSION.SDK_INT >= 23) {
			if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
				if (ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.READ_EXTERNAL_STORAGE)) {
					runOnUiThread(new PermissionRequestExplanation());
					// Wait for onClick from dialog button
					waitForUIThread(alertNotif);
				}

				runOnUiThread(new Runnable() {
					@Override
					public void run() {
						ActivityCompat.requestPermissions(mSingleton, new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, 0/*Currently unused*/);
					}
				});

				// Wait for onRequestPermissionsResults
				waitForUIThread(requestNotif);

				return requestNotif[0];
			}
		}
		return 1;
	}

	@Override
	public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
		for (int i = 0; i < permissions.length; i++) {
			if (permissions[i].equals(Manifest.permission.READ_EXTERNAL_STORAGE)) {
				synchronized (requestNotif) {
					requestNotif[0] = (grantResults[i] == PackageManager.PERMISSION_GRANTED) ? 1 : 0;
					requestNotif.notify();
				}
				break;
			}
		}
	}

	@Override
	protected String[] getLibraries() {
	        return new String[] { "SDL2", "reflectionhle" };
	}
}
