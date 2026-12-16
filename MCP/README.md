# Code Edit MCP

The MCP integration is a separate Rust process intended for Claude Desktop and compatible MCP clients over stdio. The Android app remains the editor and owns its API credentials; secrets are never passed to the MCP process.

Planned MCP tools:
- code_edit.get_active_document
- code_edit.replace_selection (requires user confirmation)
- code_edit.list_open_files
- code_edit.run_luau

GPT integrations that require remote MCP need a reachable HTTPS Streamable HTTP endpoint. A local Android server is not automatically reachable from ChatGPT cloud; remote access requires an authenticated relay or tunnel and explicit user consent.

This document defines the connection architecture. The MCP server and authenticated Android bridge are still separate implementation milestones.
