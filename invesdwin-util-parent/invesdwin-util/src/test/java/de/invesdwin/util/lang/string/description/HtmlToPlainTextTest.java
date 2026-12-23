package de.invesdwin.util.lang.string.description;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;

@NotThreadSafe
public class HtmlToPlainTextTest {

    @Test
    public void formatsAndWrapsWithoutWhitespaceRegex() {
        Assertions.assertThat(HtmlToPlainText.htmlToPlainText("<p>Hello world</p>")).isEqualTo("\nHello world\n");
        Assertions.assertThat(HtmlToPlainText.htmlToPlainText("<p> a </p>")).isEqualTo("\n a \n");
        Assertions.assertThat(HtmlToPlainText.htmlToPlainText("<li>alpha<br/>beta</li>"))
                .isEqualTo("\n * alpha\nbeta");
        Assertions.assertThat(HtmlToPlainText.htmlToPlainText(
                "<p>first line with words and then a really long second part that must wrap across width boundaries here</p>"))
                .isEqualTo("\nfirst line with words and then a really long second part that must wrap across \n"
                        + "width boundaries here\n");
        Assertions.assertThat(HtmlToPlainText.htmlToPlainText(
                "<p>a b c d e f g h i j k l m n o p q r s t u v w x y z aa bb cc dd ee ff gg hh ii jj kk ll mm nn oo pp qq rr ss tt uu vv ww xx yy zz</p>"))
                .isEqualTo("\na b c d e f g h i j k l m n o p q r s t u v w x y z aa bb cc dd ee ff gg hh ii \n"
                        + "jj kk ll mm nn oo pp qq rr ss tt uu vv ww xx yy zz\n");
        Assertions.assertThat(HtmlToPlainText.htmlToPlainText(
                "<p>  aa bb cc dd ee ff gg hh ii jj kk ll mm nn oo pp qq rr ss tt uu vv ww xx yy zz aa bb cc dd ee ff gg hh ii jj kk ll mm nn oo pp</p>"))
                .isEqualTo("\n aa bb cc dd ee ff gg hh ii jj kk ll mm nn oo pp qq rr ss tt uu vv ww xx yy zz \n"
                        + "aa bb cc dd ee ff gg hh ii jj kk ll mm nn oo pp\n");
    }

}
