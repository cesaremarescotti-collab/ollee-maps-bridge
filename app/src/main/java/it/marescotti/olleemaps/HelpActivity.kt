package it.marescotti.olleemaps

import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

/** Everything needed to use the bridge, kept with the app rather than in a chat. */
class HelpActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_help)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        title = getString(R.string.help_title)
        findViewById<TextView>(R.id.helpText).setText(R.string.help_body)
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

}
