
To publish a plugin ZIP file to the JetBrains Marketplace, upload it directly through the web portal or automate the process via Gradle. Note that for your very first release, you must upload the ZIP manually via the web interface to register the plugin. [1] (https://plugins.jetbrains.com/docs/intellij/publishing-plugin.html), [2] (https://github.com/zuozh11/copy-path-for-agent/blob/main/docs/intellij-plugin-publishing.md)

Step 1: Prepare Your ZIP Archive

• Build the distribution. Run ./gradlew buildPlugin in your project directory to generate the properly structured .zip file (typically located in build/distributions/). [1] (https://github.com/zuozh11/copy-path-for-agent/blob/main/docs/intellij-plugin-publishing.md)
• Verify constraints. Ensure the archive is under the 400 MB maximum file size and includes a valid plugin.xml. [1] (https://plugins.jetbrains.com/docs/marketplace/uploading-a-new-plugin.html), [2] (https://www.youtube.com/watch?v=4nCpkhVZsxM&t=119)
• Sign the plugin (if applicable). If you are using plugin signing, make sure the archive is signed with your certificate before uploading. [1] (https://beansoft.github.io/jetbrains/publishing-plugin.html)

Step 2: Upload via the Web Portal (First Release)

1. Log in. Sign in to the JetBrains Marketplace using your personal JetBrains Account. [1] (https://plugins.jetbrains.com/docs/intellij/publishing-plugin.html)
2. Start the upload. Click your profile icon in the top right corner and select Upload plugin (or Add new plugin from your profile page). [1] (https://plugins.jetbrains.com/docs/intellij/publishing-plugin.html), [2] (https://plugins.jetbrains.com/docs/marketplace/uploading-a-new-plugin.html)
3. Set up a Vendor Profile. If this is your first upload, accept the Developer Agreement and create a Vendor profile (individual or organization). [1] (https://www.youtube.com/watch?v=4nCpkhVZsxM&t=119), [2] (https://plugins.jetbrains.com/docs/marketplace/uploading-a-new-plugin.html)
4. Submit plugin details.
   • Select your .zip file.
   • Choose a License (if open-source, you must provide a link to the source code repository).
   • Add relevant Tags to help users filter and find your plugin.
   • (Optional) Specify a Custom Release Channel (e.g., alpha, beta, eap) if you do not want it in the default public repository yet, or check the Hidden flag to control when it goes public. [1] (https://www.youtube.com/watch?v=q6SRvHYDQkA&t=802), [2] (https://www.youtube.com/watch?v=4nCpkhVZsxM&t=119), [3] (https://plugins.jetbrains.com/docs/marketplace/uploading-a-new-plugin.html), [4] (https://plugins.jetbrains.com/docs/intellij/publishing-plugin.html)
5. Submit for review. Click the upload button. Your plugin will undergo automated compatibility checks followed by manual moderation, which typically takes up to two business days. [1] (https://plugins.jetbrains.com/docs/intellij/publishing-plugin.html), [2] (https://www.youtube.com/watch?v=q6SRvHYDQkA&t=802), [3] (https://www.youtube.com/watch?v=4nCpkhVZsxM&t=119)

Step 3: Publish Future Updates

Once your plugin is approved and listed, you can upload subsequent .zip updates in two ways:
• Manually: Go to your plugin's page on the Marketplace, navigate to the Versions tab, and click Upload update to submit the new ZIP.
• Via Gradle: Generate a permanent access token in your Marketplace profile, configure the intellijPlatform.publishing.token property in your build.gradle.kts, and run ./gradlew publishPlugin. [1] (https://plugins.jetbrains.com/docs/intellij/publishing-plugin.html), [2] (https://github.com/zuozh11/copy-path-for-agent/blob/main/docs/intellij-plugin-publishing.md)
Are you uploading a brand-new plugin or updating an existing one, and would you like the exact Gradle configuration to automate future uploads?
