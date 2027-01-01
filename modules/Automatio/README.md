# Automatio for Gephi

Ask an AI agent about the nodes you selected in [Gephi](https://gephi.org). The agent runs on a large language model (LLM) at [automatio.ai](https://automatio.ai): what you send is processed by that LLM, and its answer can be wrong. The plugin itself connects to no LLM provider and needs no model key, only an API key of automatio.ai.

The agent searches the web and reads pages. Its answer, with links to the sources, appears in a window of Gephi. It can also find one value per node and write it to a node column, to use in Appearance or in a filter.

For example:

- "What do these have in common? Link a source for each point."
- "In which country is each one based?"
- "In which year was each one founded?"

![The answer, and its values in the node table](src/img/1-main.png)

The picture shows a real answer to "In which year was each one founded?", asked about seven research institutes. The years and the pages they come from are in the two new columns "Founded" and "Founded source".

## Set up

1. In Gephi 0.11.4 or later, download the `.nbm` file from the [releases](https://github.com/automatio-co/automatio-gephi/releases), open Tools, Plugins, Downloaded, choose Add Plugins... and install it. Gephi says that the plugin is not signed.
2. Make an API key at [automatio.ai, Integrations, API Keys](https://automatio.ai/integrations?tab=api-keys) and tick "Agent runs". "Max credits per job" limits what one question can spend.
3. Choose Window, Automatio (in the Overview or the Data Laboratory), press Settings... and enter the key.

You need an account at automatio.ai. It is free to start: 1,000 credits, no card. Paid plans start at $18 a month. The question in the picture cost 63 credits.

## Use it

1. Select nodes in the Data Laboratory or in the graph, right-click and choose Ask Automatio... Or select them and press Ask... in the Automatio window; without a selection, only your question is sent.
2. Choose an example or write a question. "Names from column" decides which column the names come from.
3. To fill a column, tick "Ask for one value per node" and name the column. One question can fill up to 50 nodes.
4. Press Ask. An answer usually takes a few minutes; you can go on working. A question also goes on when Gephi is closed and started again.
5. "Write to node column" puts the values in your column and the links in a second one. Nothing is written before you press it. When every value is a number, the column is a column of numbers. Nodes with the same name get the same value.

![The question and everything of the graph that is sent](src/img/2-question.png)

## What is sent, and where

- Your question, the names shown in the dialog, a short instruction ([Goal.java](src/main/java/ai/automatio/gephi/Goal.java)) and your API key go to `https://automatio.ai`, and to no other server. Nothing is sent before you press Ask. No other column, edge or attribute is sent.
- Do not send the names of private persons, or data you may not share.
- The requests use the proxy settings of Gephi.
- The key is kept as plain text in the settings in Gephi's user folder, and the last 50 questions with their answers in `automatio/questions.json` there. Empty the field in the settings to remove the key.
- Pictures in an answer become links, so showing it loads nothing.
- The plugin itself collects no usage data. Privacy policy of the service: https://automatio.ai/privacy

The answers are written by an LLM. Check them, and cite the sources, not the answer.

## When something goes wrong

| Message | What to do |
|---|---|
| The API key is wrong or was deleted | Enter a new one in the settings. |
| This API key may not start the agent | Make a key with "Agent runs" ticked. |
| Gephi could not reach automatio.ai | Check Tools, Options, General, Proxy Settings. The plugin tries again every 30 seconds; remove the question to stop. |
| The answer has no table with values | Ask again, or copy the values by hand. |

Other problems: [open an issue](https://github.com/automatio-co/automatio-gephi/issues) or write to support@automatio.ai.

## Development

Needs a JDK 17 and Maven.

```sh
mvn package    # target/automatio-gephi-1.0.0.nbm, with the unit tests
```

`node e2e/run.mjs` installs the plugin with the plugin manager of Gephi 0.11.4 and uses it in the real window, with a server on this computer in the place of automatio.ai. It needs Gephi for Linux, a JDK 17, a screen (`xvfb-run` is enough) and `openssl`; see [CI](https://github.com/automatio-co/automatio-gephi/blob/main/.github/workflows/ci.yml). The plugin was tested on Linux, not on Windows or macOS.

The plugin is made by Automatio, not by the Gephi team. Most of the code was written with an AI assistant and tested as described here.

## License

[MIT](LICENSE). The plugin also contains [commonmark-java](https://github.com/commonmark/commonmark-java) (BSD 2-Clause) and [autolink-java](https://github.com/robinst/autolink-java) (MIT); their terms are in [THIRD-PARTY.txt](src/main/resources/ai/automatio/gephi/THIRD-PARTY.txt).
