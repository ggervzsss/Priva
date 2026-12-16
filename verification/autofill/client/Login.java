package app.priva.testlogin;

import android.app.Activity;
import android.credentials.*;
import android.graphics.drawable.Icon;
import android.os.Bundle;
import android.os.OutcomeReceiver;
import android.text.InputType;
import android.view.View;
import android.view.autofill.AutofillManager;
import android.widget.*;

// Disposable, separate UID. Only synthetic values and pass/fail output.
public class Login extends Activity {
    static final String TYPE = "android.credentials.TYPE_PASSWORD_CREDENTIAL";
    static final String PREFIX = "androidx.credentials.BUNDLE_KEY_";
    static final String USER = "demo@example.test";
    static final String FIRST = "synthetic-first", NEXT = "synthetic-next";
    TextView status;
    LinearLayout column;
    EditText name, password;

    void button(String label, View.OnClickListener listener) {
        Button button = new Button(this);
        button.setText(label);
        button.setAllCaps(false);
        button.setOnClickListener(listener);
        column.addView(button);
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(30,90,30,20);
        status = new TextView(this);
        status.setText("Disposable login");
        column.addView(status);
        button("Create login", v -> create(FIRST));
        button("Update login", v -> create(NEXT));
        button("Get login", v -> get());
        name = new EditText(this);
        name.setAutofillHints(View.AUTOFILL_HINT_USERNAME);
        name.setHint("Username");
        column.addView(name);
        password = new EditText(this);
        password.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        password.setAutofillHints(View.AUTOFILL_HINT_PASSWORD);
        password.setHint("Password");
        column.addView(password);
        button("Check fill", v -> check(name.getText().toString(),password.getText().toString()));
        button("Submit form", v -> {
            name.setText(USER);
            password.setText(NEXT);
            getSystemService(AutofillManager.class).commit();
        });
        button("Request fill", v -> {
            password.requestFocus();
            getSystemService(AutofillManager.class).requestAutofill(password);
        });
        column.setFocusableInTouchMode(true);
        column.requestFocus();
        setContentView(column);
    }

    void check(String id, String secret) {
        status.setText(!USER.equals(id) ? "Mismatch" : FIRST.equals(secret) ? "First matched" :
            NEXT.equals(secret) ? "Update matched" : "Mismatch");
    }

    void create(String secret) {
        Bundle data = new Bundle();
        data.putString(PREFIX + "ID",USER);
        data.putString(PREFIX + "PASSWORD",secret);
        Bundle display = new Bundle();
        display.putCharSequence(PREFIX + "USER_ID",USER);
        display.putParcelable(PREFIX + "CREDENTIAL_TYPE_ICON", Icon.createWithResource(this,android.R.drawable.ic_lock_lock));
        data.putBundle(PREFIX + "REQUEST_DISPLAY_INFO",display);
        CreateCredentialRequest request = new CreateCredentialRequest.Builder(TYPE,data,new Bundle()).build();
        getSystemService(CredentialManager.class).createCredential(this,request,null,getMainExecutor(),
            new OutcomeReceiver<CreateCredentialResponse,CreateCredentialException>() {
                public void onResult(CreateCredentialResponse response) { status.setText("Saved login"); }
                public void onError(CreateCredentialException e) { status.setText(e.getType()); }
            });
    }

    void get() {
        CredentialOption option = new CredentialOption.Builder(TYPE,new Bundle(),new Bundle()).build();
        GetCredentialRequest request = new GetCredentialRequest.Builder(new Bundle()).addCredentialOption(option).build();
        getSystemService(CredentialManager.class).getCredential(this,request,null,getMainExecutor(),
            new OutcomeReceiver<GetCredentialResponse,GetCredentialException>() {
                public void onResult(GetCredentialResponse response) {
                    Bundle data = response.getCredential().getData();
                    check(data.getString(PREFIX + "ID"),data.getString(PREFIX + "PASSWORD"));
                }
                public void onError(GetCredentialException e) { status.setText(e.getType()); }
            });
    }
}
