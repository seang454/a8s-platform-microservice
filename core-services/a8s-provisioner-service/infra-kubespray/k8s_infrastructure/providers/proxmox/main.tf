terraform {
  required_version = ">= 1.6.0"

  required_providers {
    proxmox = {
      source  = "bpg/proxmox"
      version = "~> 0.66"
    }
  }
}

# Reads PROXMOX_VE_ENDPOINT & PROXMOX_VE_API_TOKEN automatically from environment
provider "proxmox" {
  insecure = try(var.provider_config.insecure, true)
}

locals {
  short_id       = substr(lower(replace(var.cluster_id, "/[^a-zA-Z0-9]/", "")), 0, 8)
  cluster_prefix = "a8s-${local.short_id}"
  node_name      = try(var.provider_config.proxmox_node, "pve")
  template_id    = try(var.provider_config.template_vm_id, 9000)
  datastore_id   = try(var.provider_config.datastore_id, "local-lvm")
  bridge         = try(var.provider_config.bridge, "vmbr0")
  behind_nat     = try(var.provider_config.behind_nat, true)
  vcpu_cp        = try(var.provider_config.control_plane_vcpu, 2)
  mem_mb_cp      = try(var.provider_config.control_plane_memory_mb, 4096)
  vcpu_wk        = try(var.provider_config.worker_vcpu, 2)
  mem_mb_wk      = try(var.provider_config.worker_memory_mb, 4096)

  control_plane_specs = [
    for idx in range(var.control_plane_count) : {
      name          = format("master%02d", var.control_plane_index_offset + idx + 1)
      instance_name = format("%s-master%02d", local.cluster_prefix, var.control_plane_index_offset + idx + 1)
      role          = "control_plane"
      cores         = local.vcpu_cp
      memory_mb     = local.mem_mb_cp
      machine_type  = var.control_plane_instance_type
    }
  ]

  worker_specs = [
    for idx in range(var.worker_count) : {
      name          = format("worker%02d", var.worker_index_offset + idx + 1)
      instance_name = format("%s-worker%02d", local.cluster_prefix, var.worker_index_offset + idx + 1)
      role          = "worker"
      cores         = local.vcpu_wk
      memory_mb     = local.mem_mb_wk
      machine_type  = var.worker_instance_type
    }
  ]

  all_specs = { for s in concat(local.control_plane_specs, local.worker_specs) : s.name => s }
}

resource "proxmox_virtual_environment_vm" "node" {
  for_each = local.all_specs

  name      = each.value.instance_name
  node_name = local.node_name
  tags      = ["a8s-cluster", local.cluster_prefix, each.value.role]

  clone {
    vm_id = local.template_id
    full  = true
  }

  agent {
    enabled = true
  }

  cpu {
    cores = each.value.cores
    type  = "x86-64-v2-AES"
  }

  memory {
    dedicated = each.value.memory_mb
  }

  disk {
    datastore_id = local.datastore_id
    interface    = "scsi0"
    size         = var.disk_gb
  }

  network_device {
    bridge = local.bridge
  }

  initialization {
    ip_config {
      ipv4 {
        address = "dhcp"
      }
    }

    user_account {
      username = var.ssh_user
      keys     = [trimspace(var.ssh_public_key)]
    }
  }
}
