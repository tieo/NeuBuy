package it.bosler.neubuy;

import android.app.Notification;
import android.app.Person;
import android.os.Build;
import android.os.Bundle;

import com.google.androidbrowserhelper.trusted.DelegationService;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Chrome's way of showing the site's notifications as the app's own, which shows a thread's
 * notification (the Dealer, a hunt, a market conversation) as a conversation the way messengers
 * do: one line per message, the latest at the bottom and in the collapsed view, each with its
 * whole text.
 *
 * <p>The site's service worker keeps one notification per thread under the tag "thread:<key>" and
 * stacks the thread's latest pushes in its text, newest first, separated by a blank line, with the
 * count in its title: "Dealer (4)". Chrome hands that tag along inside the notification's platform
 * tag. Everything else passes through as Chrome built it.
 */
public class StackingDelegationService extends DelegationService {
    /** The web tag inside Chrome's platform tag of a persistent notification: "p#<origin>#1<tag>". */
    private static final Pattern THREAD_TAG = Pattern.compile("#\\dthread:");
    /** "Dealer (4)": the thread's name and how many pushes it holds. */
    private static final Pattern COUNTED = Pattern.compile("^(.*) \\((\\d+)\\)$");
    /** Between two pushes in the notification's text, as the service worker writes it. */
    private static final String BETWEEN = "\n\n";

    @Override
    public boolean onNotifyNotificationWithChannel(String platformTag, int platformId, Notification notification, String channelName) {
        Notification shown = notification;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && platformTag != null && THREAD_TAG.matcher(platformTag).find()) {
            try {
                shown = asConversation(notification);
            } catch (RuntimeException e) {
                // A notification Chrome built in a way not read here still shows, as Chrome built it.
                shown = notification;
            }
        }
        return super.onNotifyNotificationWithChannel(platformTag, platformId, shown, channelName);
    }

    private Notification asConversation(Notification notification) {
        Bundle extras = notification.extras;
        CharSequence title = extras.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence big = extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
        CharSequence text = big != null ? big : extras.getCharSequence(Notification.EXTRA_TEXT);
        if (title == null || text == null) return notification;
        boolean several = COUNTED.matcher(title).matches();
        // Newest first in the text, oldest first in a conversation.
        List<String> lines = new ArrayList<>();
        if (several) {
            for (String line : text.toString().split(BETWEEN)) {
                if (!line.trim().isEmpty()) lines.add(0, line);
            }
        } else {
            lines.add(text.toString());
        }
        // A one-to-one conversation shows its sender once, as its title: "Dealer (4)" with the count.
        Person sender = new Person.Builder().setName(title).build();
        Notification.MessagingStyle style = new Notification.MessagingStyle(new Person.Builder().setName("You").build());
        // The pushes' own times are not in the notification: they are spaced a millisecond apart
        // up to its time, which keeps their order and shows the time of the latest.
        long when = notification.when;
        for (int i = 0; i < lines.size(); i++) {
            style.addMessage(new Notification.MessagingStyle.Message(lines.get(i), when - (lines.size() - 1 - i), sender));
        }
        Notification.Builder builder = Notification.Builder.recoverBuilder(this, notification);
        builder.setStyle(style);
        return builder.build();
    }
}
